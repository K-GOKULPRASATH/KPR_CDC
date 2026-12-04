package com.kpr.pip.analytics.dto.response;

import java.math.BigDecimal;
import java.util.List;

public record AnalyticsOverviewResponse(
    String scopeDepartment,
    Integer scopePassingYear,
    long totalStudents,
    long activeStudents,
    long readyCount,
    long developingCount,
    long atRiskCount,
    BigDecimal avgReadinessScore,
    BigDecimal avgAptitudePercentage,
    BigDecimal avgCodingSolved,
    List<DepartmentBreakdownDto> departmentBreakdown,
    List<BandDistributionDto> bandDistribution,
    DataFreshnessDto dataFreshness
) {
}
