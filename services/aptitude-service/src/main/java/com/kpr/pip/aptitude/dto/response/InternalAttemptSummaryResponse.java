package com.kpr.pip.aptitude.dto.response;

import com.kpr.pip.aptitude.entity.AttemptStatus;
import com.kpr.pip.aptitude.entity.Designation;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Compact aptitude attempt summary exposed strictly over {@code /api/v1/aptitude/internal/**}.
 */
public record InternalAttemptSummaryResponse(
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
