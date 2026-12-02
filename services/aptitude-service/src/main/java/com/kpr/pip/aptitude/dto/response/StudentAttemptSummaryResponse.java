package com.kpr.pip.aptitude.dto.response;

import com.kpr.pip.aptitude.entity.AttemptStatus;
import com.kpr.pip.aptitude.entity.TestAttempt;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record StudentAttemptSummaryResponse(
    UUID attemptId,
    UUID testId,
    String testTitle,
    String department,
    AttemptStatus status,
    BigDecimal rawScore,
    BigDecimal maxScore,
    BigDecimal percentage,
    boolean passed,
    int strikeCount,
    int maxStrikes,
    Instant startedAt,
    Instant submittedAt
) {
    public static StudentAttemptSummaryResponse from(TestAttempt attempt) {
        return new StudentAttemptSummaryResponse(
            attempt.getId(),
            attempt.getTest().getId(),
            attempt.getTest().getTitle(),
            attempt.getTest().getDepartment(),
            attempt.getStatus(),
            attempt.getRawScore(),
            attempt.getMaxScore(),
            attempt.getPercentage(),
            attempt.isPassed(),
            attempt.getStrikeCount(),
            attempt.getTest().getMaxStrikes(),
            attempt.getStartedAt(),
            attempt.getSubmittedAt()
        );
    }
}
