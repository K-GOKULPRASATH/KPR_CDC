package com.kpr.pip.compiler.sandbox;

import java.nio.file.Path;
import java.nio.file.Paths;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties controlling bounded sandbox execution on 512 MB Render instances.
 */
@ConfigurationProperties(prefix = "app.sandbox")
public record SandboxProperties(
    String root,
    int maxConcurrentExecutions,
    long queueAcquireTimeoutMs,
    int defaultTimeoutMs,
    int maxTimeoutMs,
    long compileTimeoutMs,
    long totalBudgetMs,
    int maxTestCases,
    int maxSourceLength,
    int maxOutputBytes,
    int cpuSeconds,
    int memoryMb,
    int maxProcesses,
    int maxFileMb
) {
    public SandboxProperties {
        if (maxConcurrentExecutions <= 0) {
            maxConcurrentExecutions = 1;
        }
        if (queueAcquireTimeoutMs <= 0) {
            queueAcquireTimeoutMs = 2000L;
        }
        if (defaultTimeoutMs <= 0) {
            defaultTimeoutMs = 3000;
        }
        if (maxTimeoutMs <= 0) {
            maxTimeoutMs = 5000;
        }
        if (compileTimeoutMs <= 0) {
            compileTimeoutMs = 10000L;
        }
        if (totalBudgetMs <= 0) {
            totalBudgetMs = 25000L;
        }
        if (maxTestCases <= 0) {
            maxTestCases = 20;
        }
        if (maxSourceLength <= 0) {
            maxSourceLength = 65536;
        }
        if (maxOutputBytes <= 0) {
            maxOutputBytes = 65536;
        }
        if (cpuSeconds <= 0) {
            cpuSeconds = 5;
        }
        if (memoryMb <= 0) {
            memoryMb = 256;
        }
        if (maxProcesses <= 0) {
            maxProcesses = 32;
        }
        if (maxFileMb <= 0) {
            maxFileMb = 16;
        }
    }

    /**
     * Resolves the configured sandbox root directory, defaulting under the OS temp folder when blank.
     */
    public Path resolvedWorkspaceRoot() {
        if (root != null && !root.isBlank()) {
            return Paths.get(root.trim()).toAbsolutePath().normalize();
        }
        return Paths.get(System.getProperty("java.io.tmpdir"), "kpr-compiler-workspaces")
            .toAbsolutePath()
            .normalize();
    }
}
