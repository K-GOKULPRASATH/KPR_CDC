package com.kpr.pip.analytics.dto.response;

import com.kpr.pip.analytics.entity.CohortType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record CohortDetailResponse(
    UUID id,
    String name,
    String description,
    CohortType cohortType,
    String department,
    Integer targetPassingYear,
    Map<String, Object> filterCriteria,
    boolean archived,
    long memberCount,
    BigDecimal avgReadinessScore,
    long readyCount,
    long developingCount,
    long atRiskCount,
    UUID createdBy,
    Instant createdAt,
    Instant updatedAt
) {
}
