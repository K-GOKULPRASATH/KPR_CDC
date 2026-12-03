package com.kpr.pip.compiler.sandbox;

import com.kpr.pip.compiler.entity.ProgrammingLanguage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Compiles and executes C++17 programs (`main.cpp`) using g++ and OS resource limits on Linux.
 */
@Component
public class CppRunner implements LanguageRunner {

    private static final String SOURCE_FILE = "main.cpp";

    @Override
    public ProgrammingLanguage language() {
        return ProgrammingLanguage.CPP;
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
        String outputBinary = ProcessExecutor.isWindows() ? "main.exe" : "main";
        return executor.execute(
            List.of("g++", "-O2", "-std=c++17", "-pipe", SOURCE_FILE, "-o", outputBinary),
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
        if (ProcessExecutor.isWindows()) {
            return executor.execute(
                List.of(workDir.resolve("main.exe").toAbsolutePath().toString()),
                workDir,
                stdinInput,
                timeoutMs,
                properties.maxOutputBytes()
            );
        }

        long memoryKb = Math.max(64L, properties.memoryMb()) * 1024L;
        long fileBlocks = Math.max(1L, properties.maxFileMb()) * 2048L;
        String wrappedCmd = String.format(
            "ulimit -t %d -v %d -f %d && exec ./main",
            properties.cpuSeconds(),
            memoryKb,
            fileBlocks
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
