package com.kpr.pip.analytics.dto.response;

import java.time.Instant;
import java.util.List;

public record DataFreshnessDto(
    Instant lastSyncedAt,
    boolean stale,
    int staleThresholdMinutes,
    List<SourceSyncStatusDto> sources
) {
}
