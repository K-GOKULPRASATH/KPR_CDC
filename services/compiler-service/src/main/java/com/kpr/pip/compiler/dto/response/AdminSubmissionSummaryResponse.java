package com.kpr.pip.compiler.dto.response;

import com.kpr.pip.compiler.entity.CodingSubmission;
import com.kpr.pip.compiler.entity.Designation;
import com.kpr.pip.compiler.entity.ProgrammingLanguage;
import com.kpr.pip.compiler.entity.SubmissionVerdict;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record AdminSubmissionSummaryResponse(
    UUID id,
    UUID studentId,
    String studentEmail,
    String studentDepartment,
    Integer studentPassingYear,
    Designation studentDesignation,
    ProgrammingLanguage language,
    SubmissionVerdict verdict,
    int passedCases,
    int totalCases,
    BigDecimal scorePercentage,
    long executionTimeMs,
    Instant submittedAt
) {
    public static AdminSubmissionSummaryResponse from(CodingSubmission sub) {
        return new AdminSubmissionSummaryResponse(
            sub.getId(),
            sub.getStudentId(),
            sub.getStudentEmail(),
            sub.getStudentDepartment(),
            sub.getStudentPassingYear(),
            sub.getStudentDesignation(),
            sub.getLanguage(),
            sub.getVerdict(),
            sub.getPassedCases(),
            sub.getTotalCases(),
            sub.getScorePercentage(),
            sub.getExecutionTimeMs(),
            sub.getSubmittedAt()
        );
    }
}
