package com.kpr.pip.analytics.dto.internal;

import com.kpr.pip.analytics.entity.AttemptStatus;
import com.kpr.pip.analytics.entity.Designation;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record UpstreamAttemptSummaryDto(
    UUID attemptId,
    UUID testId,
    String testTitle,
    String testDepartment,
    UUID studentId,
    String studentEmail,
    String studentDepartment,
    Integer studentPassingYear,
    Designation studentDesignation,
    AttemptStatus status,
    BigDecimal rawScore,
    BigDecimal maxScore,
    BigDecimal percentage,
    boolean passed,
    int strikeCount,
    Instant startedAt,
    Instant submittedAt,
    Instant updatedAt
) {
}
