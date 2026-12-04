package com.kpr.pip.analytics.dto.response;

import java.util.List;

public record StudentReadinessDetailResponse(
    StudentReadinessSummaryResponse snapshot,
    List<StudentAptitudeAttemptItem> recentAptitudeAttempts,
    List<StudentCodingSubmissionItem> recentCodingSubmissions,
    List<StudentCohortMembershipItem> cohorts,
    List<StudentDriveStatusResponse> drives
) {
}
