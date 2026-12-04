package com.kpr.pip.analytics.dto.response;

import java.time.Instant;
import java.util.List;

public record SyncStatusResponse(
    boolean syncInProgress,
    Instant nextAllowedSyncAt,
    DataFreshnessDto dataFreshness
) {
}
