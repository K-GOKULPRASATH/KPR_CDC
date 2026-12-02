package com.kpr.pip.aptitude.dto.response;

import com.kpr.pip.aptitude.entity.AttemptStatus;
import com.kpr.pip.aptitude.entity.TestAttempt;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record AttemptResultResponse(
    UUID attemptId,
    UUID testId,
    String testTitle,
    AttemptStatus status,
    BigDecimal rawScore,
    BigDecimal maxScore,
    BigDecimal percentage,
    boolean passed,
    int correctCount,
    int wrongCount,
    int unansweredCount,
    int strikeCount,
    int maxStrikes,
    Instant startedAt,
    Instant submittedAt
) {
    public static AttemptResultResponse from(TestAttempt attempt) {
        return new AttemptResultResponse(
            attempt.getId(),
            attempt.getTest().getId(),
            attempt.getTest().getTitle(),
            attempt.getStatus(),
            attempt.getRawScore(),
            attempt.getMaxScore(),
            attempt.getPercentage(),
            attempt.isPassed(),
            attempt.getCorrectCount(),
            attempt.getWrongCount(),
            attempt.getUnansweredCount(),
            attempt.getStrikeCount(),
            attempt.getTest().getMaxStrikes(),
            attempt.getStartedAt(),
            attempt.getSubmittedAt()
        );
    }
}
