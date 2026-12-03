package com.kpr.pip.compiler.dto.response;

import com.kpr.pip.compiler.entity.ProgrammingLanguage;
import com.kpr.pip.compiler.entity.SubmissionVerdict;

/**
 * Ephemeral execution result returned by stateless scratchpad / custom-stdin runs.
 */
public record RunCodeResponse(
    ProgrammingLanguage language,
    SubmissionVerdict verdict,
    String stdout,
    String stderr,
    long executionTimeMs,
    boolean timedOut,
    boolean compiled
) {
}
