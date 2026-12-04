package com.kpr.pip.analytics.dto.response;

import com.kpr.pip.analytics.entity.CohortType;
import java.time.Instant;
import java.util.UUID;

public record StudentCohortMembershipItem(
    UUID cohortId,
    String name,
    CohortType cohortType,
    String department,
    Integer targetPassingYear,
    Instant addedAt
) {
}
