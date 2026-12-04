package com.kpr.pip.analytics.dto.response;

import com.kpr.pip.analytics.entity.AttemptStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record StudentAptitudeAttemptItem(
    UUID attemptId,
    UUID testId,
    String testTitle,
    AttemptStatus status,
    BigDecimal rawScore,
    BigDecimal maxScore,
    BigDecimal percentage,
    boolean passed,
    int strikeCount,
    Instant startedAt,
    Instant submittedAt
) {
}
