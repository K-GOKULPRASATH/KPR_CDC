package com.kpr.pip.compiler.dto.response;

import com.kpr.pip.compiler.entity.CodingSubmission;
import com.kpr.pip.compiler.entity.Designation;
import com.kpr.pip.compiler.entity.ProgrammingLanguage;
import com.kpr.pip.compiler.entity.SubmissionVerdict;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record AdminSubmissionDetailResponse(
    UUID id,
    UUID problemId,
    String problemTitle,
    UUID studentId,
    String studentEmail,
    String studentDepartment,
    Integer studentPassingYear,
    Designation studentDesignation,
    ProgrammingLanguage language,
    String sourceCode,
    SubmissionVerdict verdict,
    int passedCases,
    int totalCases,
    BigDecimal scorePercentage,
    long executionTimeMs,
    String compilerStderr,
    Instant submittedAt,
    List<AdminSubmissionCaseResultDto> caseResults
) {
    public static AdminSubmissionDetailResponse from(
        CodingSubmission sub,
        List<AdminSubmissionCaseResultDto> caseResults
    ) {
        return new AdminSubmissionDetailResponse(
            sub.getId(),
            sub.getProblem().getId(),
            sub.getProblem().getTitle(),
            sub.getStudentId(),
            sub.getStudentEmail(),
            sub.getStudentDepartment(),
            sub.getStudentPassingYear(),
            sub.getStudentDesignation(),
            sub.getLanguage(),
            sub.getSourceCode(),
            sub.getVerdict(),
            sub.getPassedCases(),
            sub.getTotalCases(),
            sub.getScorePercentage(),
            sub.getExecutionTimeMs(),
            sub.getCompilerStderr(),
            sub.getSubmittedAt(),
            caseResults
        );
    }
}
