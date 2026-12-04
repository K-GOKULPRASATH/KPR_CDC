package com.kpr.pip.analytics.dto.response;

import com.kpr.pip.analytics.entity.DriveStatus;
import com.kpr.pip.analytics.entity.ShortlistStage;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record PlacementDriveDetailResponse(
    UUID id,
    String companyName,
    String roleTitle,
    String description,
    Instant driveDate,
    List<String> eligibleDepartments,
    int targetPassingYear,
    BigDecimal minReadinessScore,
    BigDecimal minAptitudePercentage,
    int minCodingSolved,
    int maxProctoringStrikes,
    boolean excludeEliminated,
    UUID cohortId,
    DriveStatus status,
    long totalCandidates,
    Map<ShortlistStage, Long> stageCounts,
    UUID createdBy,
    Instant createdAt,
    Instant updatedAt
) {
}
