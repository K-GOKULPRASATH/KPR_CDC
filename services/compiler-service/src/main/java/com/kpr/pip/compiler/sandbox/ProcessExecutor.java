package com.kpr.pip.compiler.sandbox;

import com.kpr.pip.compiler.exception.SandboxUnavailableException;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import org.springframework.stereotype.Component;

/**
 * Executes untrusted child processes with sanitized environments, async bounded stream draining,
 * strict wall-clock timeouts, and recursive process-tree termination.
 */
@Component
public class ProcessExecutor {

    private static final int STREAM_READ_BUFFER_BYTES = 4096;

    /**
     * Executes {@code command} inside {@code workDir}, piping optional {@code stdin} and capping
     * captured stdout/stderr at {@code maxOutputBytes}.
     */
    public ProcessExecutionResult execute(
        List<String> command,
        Path workDir,
        String stdin,
        long timeoutMs,
        int maxOutputBytes
    ) {
        ProcessBuilder pb = new ProcessBuilder(command);
        pb.directory(workDir.toFile());
        sanitizeEnvironment(pb.environment(), workDir);

        long startNanos = System.nanoTime();
        Process process;
        try {
            process = pb.start();
        } catch (IOException ex) {
            throw new SandboxUnavailableException(
                "Required compiler or runtime binary could not be started: " + command.getFirst(),
                ex
            );
        }

        // Start async output drainers BEFORE waitFor() so child writes cannot block on full OS pipes.
        StreamCollector stdoutCollector = new StreamCollector(process.getInputStream(), maxOutputBytes);
        StreamCollector stderrCollector = new StreamCollector(process.getErrorStream(), maxOutputBytes);
        Thread stdoutThread = Thread.ofVirtual().name("sandbox-stdout").start(stdoutCollector);
        Thread stderrThread = Thread.ofVirtual().name("sandbox-stderr").start(stderrCollector);

        try (OutputStream stdinStream = process.getOutputStream()) {
            if (stdin != null && !stdin.isEmpty()) {
                stdinStream.write(stdin.getBytes(StandardCharsets.UTF_8));
                stdinStream.flush();
            }
        } catch (IOException ignored) {
            // Child process may exit immediately before reading stdin (e.g., runtime error or syntax error).
        }

        boolean finished;
        try {
            finished = process.waitFor(timeoutMs, TimeUnit.MILLISECONDS);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            destroyProcessTree(process);
            joinQuietly(stdoutThread);
            joinQuietly(stderrThread);
            long elapsed = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos);
            return new ProcessExecutionResult(-1, stdoutCollector.asText(), "Execution interrupted.", true, elapsed);
        }

        if (!finished) {
            destroyProcessTree(process);
            joinQuietly(stdoutThread);
            joinQuietly(stderrThread);
            long elapsed = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos);
            return new ProcessExecutionResult(
                -1,
                stdoutCollector.asText(),
                appendTimeoutNote(stderrCollector.asText(), timeoutMs),
                true,
                elapsed
            );
        }

        joinQuietly(stdoutThread);
        joinQuietly(stderrThread);
        long elapsed = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos);
        return new ProcessExecutionResult(
            process.exitValue(),
            stdoutCollector.asText(),
            stderrCollector.asText(),
            false,
            elapsed
        );
    }

    private void sanitizeEnvironment(Map<String, String> env, Path workDir) {
        String existingPath = env.get("PATH");
        String existingSystemRoot = env.get("SystemRoot");
        String existingJavaHome = System.getProperty("java.home");
        env.clear();

        if (isWindows()) {
            if (existingSystemRoot != null && !existingSystemRoot.isBlank()) {
                env.put("SystemRoot", existingSystemRoot);
            }
            if (existingPath != null && !existingPath.isBlank()) {
                env.put("PATH", existingPath);
            }
            env.put("TEMP", workDir.toAbsolutePath().toString());
            env.put("TMP", workDir.toAbsolutePath().toString());
        } else {
            String basePath = "/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin";
            if (existingJavaHome != null && !existingJavaHome.isBlank()) {
                basePath = existingJavaHome + "/bin:" + basePath;
            }
            env.put("PATH", basePath);
            env.put("LANG", "C.UTF-8");
            env.put("LC_ALL", "C.UTF-8");
            env.put("HOME", workDir.toAbsolutePath().toString());
            env.put("TMPDIR", workDir.toAbsolutePath().toString());
        }
    }

    private void destroyProcessTree(Process process) {
        try {
            process.descendants().forEach(ProcessHandle::destroyForcibly);
        } catch (Exception ignored) {
            // Best-effort descendant cleanup before destroying root process.
        }
        process.destroyForcibly();
    }

    private void joinQuietly(Thread thread) {
        try {
            thread.join(1000L);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }

    private String appendTimeoutNote(String stderr, long timeoutMs) {
        String note = "Time Limit Exceeded (" + timeoutMs + " ms)";
        if (stderr == null || stderr.isBlank()) {
            return note;
        }
        return stderr + System.lineSeparator() + note;
    }

    public static boolean isWindows() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
    }

    private static final class StreamCollector implements Runnable {

        private final InputStream input;
        private final int maxBytes;
        private final ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        private boolean truncated = false;

        private StreamCollector(InputStream input, int maxBytes) {
            this.input = input;
            this.maxBytes = Math.max(1024, maxBytes);
        }

        @Override
        public void run() {
            byte[] chunk = new byte[STREAM_READ_BUFFER_BYTES];
            try (InputStream stream = input) {
                int read;
                while ((read = stream.read(chunk)) != -1) {
                    int remaining = maxBytes - buffer.size();
                    if (remaining > 0) {
                        int toWrite = Math.min(read, remaining);
                        buffer.write(chunk, 0, toWrite);
                        if (toWrite < read) {
                            truncated = true;
                        }
                    } else {
                        truncated = true;
                    }
                }
            } catch (IOException ignored) {
                // Stream closes automatically when process exits or is killed.
            }
        }

        private String asText() {
            String raw = buffer.toString(StandardCharsets.UTF_8);
            if (!truncated) {
                return raw;
            }
            return raw + "\n...[output truncated at " + maxBytes + " bytes]";
        }
    }
}
