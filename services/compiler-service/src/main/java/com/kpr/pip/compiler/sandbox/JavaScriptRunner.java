package com.kpr.pip.compiler.sandbox;

import com.kpr.pip.compiler.entity.ProgrammingLanguage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Executes JavaScript programs (`main.js`) with Node.js V8 heap caps.
 */
@Component
public class JavaScriptRunner implements LanguageRunner {

    private static final String SOURCE_FILE = "main.js";

    @Override
    public ProgrammingLanguage language() {
        return ProgrammingLanguage.JAVASCRIPT;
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
        String nodeBinary = ProcessExecutor.isWindows() ? "node.exe" : "node";
        return executor.execute(
            List.of(nodeBinary, "--max-old-space-size=128", SOURCE_FILE),
            workDir,
            stdinInput,
            timeoutMs,
            properties.maxOutputBytes()
        );
    }
}
