package com.kpr.pip.aptitude.dto.response;

import com.kpr.pip.aptitude.entity.AttemptStatus;
import com.kpr.pip.aptitude.entity.Designation;
import com.kpr.pip.aptitude.entity.TestAttempt;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record AdminAttemptSummaryResponse(
    UUID attemptId,
    UUID testId,
    UUID studentId,
    String studentEmail,
    String studentDepartment,
    Integer studentPassingYear,
    Designation studentDesignation,
    AttemptStatus status,
    int strikeCount,
    BigDecimal rawScore,
    BigDecimal maxScore,
    BigDecimal percentage,
    boolean passed,
    Instant startedAt,
    Instant submittedAt
) {
    public static AdminAttemptSummaryResponse from(TestAttempt attempt) {
        return new AdminAttemptSummaryResponse(
            attempt.getId(),
            attempt.getTest().getId(),
            attempt.getStudentId(),
            attempt.getStudentEmail(),
            attempt.getStudentDepartment(),
            attempt.getStudentPassingYear(),
            attempt.getStudentDesignation(),
            attempt.getStatus(),
            attempt.getStrikeCount(),
            attempt.getRawScore(),
            attempt.getMaxScore(),
            attempt.getPercentage(),
            attempt.isPassed(),
            attempt.getStartedAt(),
            attempt.getSubmittedAt()
        );
    }
}
