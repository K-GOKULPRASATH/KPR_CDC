package com.kpr.pip.compiler.sandbox;

import com.kpr.pip.compiler.entity.ProgrammingLanguage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Strategy contract for compiling and executing untrusted source code in a specific language.
 */
public interface LanguageRunner {

    /**
     * Returns the programming language implemented by this runner.
     */
    ProgrammingLanguage language();

    /**
     * Writes source code into the isolated workspace using the canonical filename for the language.
     */
    Path writeSourceFile(Path workDir, String sourceCode) throws IOException;

    /**
     * Compiles the written source file when required, returning {@code null} for interpreted languages.
     */
    default ProcessExecutionResult compile(
        Path workDir,
        ProcessExecutor executor,
        SandboxProperties properties
    ) {
        return null;
    }

    /**
     * Executes a single test case against the prepared artifact inside {@code workDir}.
     */
    ProcessExecutionResult runCase(
        Path workDir,
        String stdinInput,
        long timeoutMs,
        ProcessExecutor executor,
        SandboxProperties properties
    );

    /**
     * Helper to write UTF-8 source files safely into the isolated workspace.
     */
    static Path writeUtf8(Path workDir, String filename, String sourceCode) throws IOException {
        Path file = workDir.resolve(filename);
        Files.writeString(file, sourceCode, StandardCharsets.UTF_8);
        return file;
    }
}
