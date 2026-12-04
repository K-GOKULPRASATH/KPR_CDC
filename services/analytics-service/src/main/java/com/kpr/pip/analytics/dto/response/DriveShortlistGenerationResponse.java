package com.kpr.pip.analytics.dto.response;

import java.time.Instant;
import java.util.UUID;

public record DriveShortlistGenerationResponse(
    UUID driveId,
    int newlyAddedCount,
    int existingPreservedCount,
    int ineligibleEvaluatedCount,
    int totalShortlistCount,
    Instant generatedAt
) {
}
