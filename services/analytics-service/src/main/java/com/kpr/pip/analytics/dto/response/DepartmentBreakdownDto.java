package com.kpr.pip.analytics.dto.response;

import java.math.BigDecimal;

public record DepartmentBreakdownDto(
    String department,
    long totalStudents,
    long readyCount,
    long developingCount,
    long atRiskCount,
    BigDecimal avgReadinessScore,
    BigDecimal avgAptitudePercentage,
    BigDecimal avgCodingSolved
) {
}
