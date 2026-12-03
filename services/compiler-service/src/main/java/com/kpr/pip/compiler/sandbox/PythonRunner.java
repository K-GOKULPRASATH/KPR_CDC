package com.kpr.pip.compiler.sandbox;

import com.kpr.pip.compiler.entity.ProgrammingLanguage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Executes Python 3 programs (`main.py`) in isolated mode (`-I`).
 */
@Component
public class PythonRunner implements LanguageRunner {

    private static final String SOURCE_FILE = "main.py";

    @Override
    public ProgrammingLanguage language() {
        return ProgrammingLanguage.PYTHON;
    }

    @Override
    public Path writeSourceFile(Path workDir, String sourceCode) throws IOException {
        return LanguageRunner.writeUtf8(workDir, SOURCE_FILE, sourceCode);
    }

    @Override
    public ProcessExecutionResult runCase(
        Path workDir,
        String stdinInput,
        long timeoutMs,
        ProcessExecutor executor,
        SandboxProperties properties
    ) {
        if (ProcessExecutor.isWindows()) {
            return executor.execute(
                List.of("python", "-I", SOURCE_FILE),
                workDir,
                stdinInput,
                timeoutMs,
                properties.maxOutputBytes()
            );
        }

        long memoryKb = Math.max(128L, properties.memoryMb()) * 1024L;
        long fileBlocks = Math.max(1L, properties.maxFileMb()) * 2048L;
        String wrappedCmd = String.format(
            "ulimit -t %d -v %d -f %d && exec python3 -I %s",
            properties.cpuSeconds(),
            memoryKb,
            fileBlocks,
            SOURCE_FILE
        );
        return executor.execute(
            List.of("sh", "-c", wrappedCmd),
            workDir,
            stdinInput,
            timeoutMs,
            properties.maxOutputBytes()
        );
    }
}
