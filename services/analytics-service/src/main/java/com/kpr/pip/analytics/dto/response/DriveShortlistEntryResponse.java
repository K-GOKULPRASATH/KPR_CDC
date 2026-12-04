package com.kpr.pip.analytics.dto.response;

import com.kpr.pip.analytics.entity.Designation;
import com.kpr.pip.analytics.entity.ReadinessBand;
import com.kpr.pip.analytics.entity.ShortlistStage;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record DriveShortlistEntryResponse(
    UUID id,
    UUID driveId,
    UUID studentId,
    String studentName,
    String studentEmail,
    String department,
    Integer passingYear,
    Designation designation,
    boolean eligibilityMatched,
    ShortlistStage stage,
    BigDecimal readinessScoreAtEval,
    BigDecimal aptitudeAvgAtEval,
    int codingSolvedAtEval,
    BigDecimal currentReadinessScore,
    ReadinessBand currentReadinessBand,
    String reviewerNotes,
    UUID updatedBy,
    Instant updatedAt
) {
}
