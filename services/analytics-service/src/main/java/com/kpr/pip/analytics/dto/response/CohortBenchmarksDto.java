package com.kpr.pip.analytics.dto.response;

import java.math.BigDecimal;

public record CohortBenchmarksDto(
    String department,
    Integer passingYear,
    int cohortSize,
    BigDecimal avgReadinessScore,
    BigDecimal avgAptitudePercentage,
    BigDecimal avgCodingSolved,
    BigDecimal studentPercentile,
    long readyCount,
    long developingCount,
    long atRiskCount
) {
}
