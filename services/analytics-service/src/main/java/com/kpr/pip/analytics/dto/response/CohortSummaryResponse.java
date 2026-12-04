package com.kpr.pip.analytics.dto.response;

import com.kpr.pip.analytics.entity.CohortType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record CohortSummaryResponse(
    UUID id,
    String name,
    String description,
    CohortType cohortType,
    String department,
    Integer targetPassingYear,
    boolean archived,
    long memberCount,
    BigDecimal avgReadinessScore,
    UUID createdBy,
    Instant createdAt,
    Instant updatedAt
) {
}
