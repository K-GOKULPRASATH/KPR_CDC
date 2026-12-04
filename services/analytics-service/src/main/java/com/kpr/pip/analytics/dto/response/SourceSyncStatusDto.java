package com.kpr.pip.analytics.dto.response;

import com.kpr.pip.analytics.entity.SyncSource;
import com.kpr.pip.analytics.entity.SyncStatus;
import java.time.Instant;

public record SourceSyncStatusDto(
    SyncSource source,
    SyncStatus status,
    Instant lastCursorAt,
    Instant lastSyncStartedAt,
    Instant lastSyncCompletedAt,
    int recordsSyncedLastRun,
    long totalRecordsSynced,
    String lastErrorMessage
) {
}
