package com.kpr.pip.compiler.dto.response;

import com.kpr.pip.compiler.entity.SubmissionVerdict;
import java.util.List;
import java.util.UUID;

public record InternalExecuteResponse(
    UUID executionId,
    SubmissionVerdict status,
    String compilerStderr,
    List<InternalTestCaseResult> results
) {
    public record InternalTestCaseResult(
        boolean passed,
        String stdout,
        String stderr,
        long executionTimeMs,
        SubmissionVerdict status
    ) {
    }
}
