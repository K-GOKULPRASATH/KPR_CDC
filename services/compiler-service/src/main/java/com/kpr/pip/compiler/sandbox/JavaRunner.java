package com.kpr.pip.compiler.sandbox;

import com.kpr.pip.compiler.entity.ProgrammingLanguage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Compiles and executes Java 21 programs (`Main.java`) with JVM heap limits.
 */
@Component
public class JavaRunner implements LanguageRunner {

    private static final String SOURCE_FILE = "Main.java";

    @Override
    public ProgrammingLanguage language() {
        return ProgrammingLanguage.JAVA;
    }

    @Override
    public Path writeSourceFile(Path workDir, String sourceCode) throws IOException {
        return LanguageRunner.writeUtf8(workDir, SOURCE_FILE, sourceCode);
    }

    @Override
    public ProcessExecutionResult compile(
        Path workDir,
        ProcessExecutor executor,
        SandboxProperties properties
    ) {
        String javacBinary = resolveJdkBinary("javac");
        return executor.execute(
            List.of(javacBinary, "-encoding", "UTF-8", SOURCE_FILE),
            workDir,
            "",
            properties.compileTimeoutMs(),
            properties.maxOutputBytes()
        );
    }

    @Override
    public ProcessExecutionResult runCase(
        Path workDir,
        String stdinInput,
        long timeoutMs,
        ProcessExecutor executor,
        SandboxProperties properties
    ) {
        String javaBinary = resolveJdkBinary("java");
        return executor.execute(
            List.of(
                javaBinary,
                "-Xmx128m",
                "-Xms16m",
                "-XX:+UseSerialGC",
                "-XX:ActiveProcessorCount=1",
                "-Djava.awt.headless=true",
                "-cp",
                workDir.toAbsolutePath().toString(),
                "Main"
            ),
            workDir,
            stdinInput,
            timeoutMs,
            properties.maxOutputBytes()
        );
    }

    private String resolveJdkBinary(String toolName) {
        String executable = ProcessExecutor.isWindows() ? toolName + ".exe" : toolName;
        String javaHome = System.getProperty("java.home");
        if (javaHome != null && !javaHome.isBlank()) {
            Path candidate = Path.of(javaHome, "bin", executable);
            if (Files.isExecutable(candidate) || Files.exists(candidate)) {
                return candidate.toAbsolutePath().toString();
            }
        }
        return executable;
    }
}
