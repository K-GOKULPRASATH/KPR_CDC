package com.kpr.pip.analytics.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record ReadinessConfigResponse(
    UUID id,
    String name,
    String department,
    Integer targetPassingYear,
    BigDecimal aptitudeWeight,
    BigDecimal codingWeight,
    BigDecimal consistencyWeight,
    int minAptitudeTests,
    int minCodingSolved,
    BigDecimal readyThresholdScore,
    BigDecimal developingThresholdScore,
    boolean active,
    UUID createdBy,
    Instant createdAt,
    Instant updatedAt
) {
}
