package com.kpr.pip.compiler.sandbox;

/**
 * Bounded execution output from a single OS process invocation.
 */
public record ProcessExecutionResult(
    int exitCode,
    String stdout,
    String stderr,
    boolean timedOut,
    long durationMs
) {
}
