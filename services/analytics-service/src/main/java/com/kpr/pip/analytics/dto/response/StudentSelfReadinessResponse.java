package com.kpr.pip.analytics.dto.response;

import java.util.List;

/**
 * Student-facing self-service readiness payload containing zero peer PII.
 */
public record StudentSelfReadinessResponse(
    StudentReadinessSummaryResponse profile,
    CohortBenchmarksDto cohortBenchmarks,
    ReadinessConfigResponse activeConfig,
    List<StudentAptitudeAttemptItem> recentAptitudeAttempts,
    List<StudentCodingSubmissionItem> recentCodingSubmissions,
    DataFreshnessDto dataFreshness
) {
}
