package com.kpr.pip.compiler.dto.response;

import com.kpr.pip.compiler.entity.SubmissionCaseResult;
import com.kpr.pip.compiler.entity.SubmissionVerdict;
import java.util.UUID;

/**
 * Student-safe per-test-case result DTO.
 * Security invariant: hidden test cases expose only caseOrder, sample=false, passed, caseVerdict, and timing;
 * stdinInput, expectedOutput, actualStdout, and stderr are strictly forced to null.
 */
public record StudentSubmissionCaseResultDto(
    UUID id,
    Integer caseOrder,
    boolean sample,
    boolean passed,
    SubmissionVerdict caseVerdict,
    Long executionTimeMs,
    String stdinInput,
    String expectedOutput,
    String actualStdout,
    String stderr
) {
    /**
     * Maps a {@link SubmissionCaseResult} while masking all input/output payloads for hidden cases.
     */
    public static StudentSubmissionCaseResultDto from(SubmissionCaseResult res) {
        if (!res.isSample()) {
            return new StudentSubmissionCaseResultDto(
                res.getId(),
                res.getCaseOrder(),
                false,
                res.isPassed(),
                res.getCaseVerdict(),
                res.getExecutionTimeMs(),
                null,
                null,
                null,
                null
            );
        }
        return new StudentSubmissionCaseResultDto(
            res.getId(),
            res.getCaseOrder(),
            true,
            res.isPassed(),
            res.getCaseVerdict(),
            res.getExecutionTimeMs(),
            res.getTestCase() != null ? res.getTestCase().getStdinInput() : null,
            res.getTestCase() != null ? res.getTestCase().getExpectedOutput() : null,
            res.getActualStdout(),
            res.getStderr()
        );
    }
}
