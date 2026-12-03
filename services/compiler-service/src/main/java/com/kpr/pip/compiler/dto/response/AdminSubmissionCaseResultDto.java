package com.kpr.pip.compiler.dto.response;

import com.kpr.pip.compiler.entity.CodingTestCase;
import com.kpr.pip.compiler.entity.SubmissionCaseResult;
import com.kpr.pip.compiler.entity.SubmissionVerdict;

public record AdminSubmissionCaseResultDto(
    int caseOrder,
    boolean isSample,
    boolean passed,
    SubmissionVerdict caseVerdict,
    long executionTimeMs,
    String input,
    String expectedOutput,
    String actualStdout,
    String stderr
) {
    public static AdminSubmissionCaseResultDto from(SubmissionCaseResult res) {
        CodingTestCase tc = res.getTestCase();
        return new AdminSubmissionCaseResultDto(
            res.getCaseOrder(),
            res.isSample(),
            res.isPassed(),
            res.getCaseVerdict(),
            res.getExecutionTimeMs(),
            tc != null ? tc.getStdinInput() : null,
            tc != null ? tc.getExpectedOutput() : null,
            res.getActualStdout(),
            res.getStderr()
        );
    }
}
