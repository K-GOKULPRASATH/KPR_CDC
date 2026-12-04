package com.kpr.pip.analytics.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * Tracks incremental pull watermarks and status per upstream microservice.
 */
@Entity
@Table(name = "sync_checkpoints")
public class SyncCheckpoint {

    @Id
    @Enumerated(EnumType.STRING)
    @Column(name = "source_name", nullable = false, length = 30)
    private SyncSource sourceName;

    @Column(name = "last_cursor_at")
    private Instant lastCursorAt;

    @Column(name = "last_sync_started_at")
    private Instant lastSyncStartedAt;

    @Column(name = "last_sync_completed_at")
    private Instant lastSyncCompletedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "last_sync_status", nullable = false, length = 20)
    private SyncStatus lastSyncStatus = SyncStatus.NEVER_RUN;

    @Column(name = "records_synced_last_run", nullable = false)
    private int recordsSyncedLastRun;

    @Column(name = "total_records_synced", nullable = false)
    private long totalRecordsSynced;

    @Column(name = "last_error_message", length = 500)
    private String lastErrorMessage;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public SyncCheckpoint() {
    }

    @PrePersist
    @PreUpdate
    protected void touchUpdatedAt() {
        this.updatedAt = Instant.now();
        if (this.lastSyncStatus == null) {
            this.lastSyncStatus = SyncStatus.NEVER_RUN;
        }
    }

    public SyncSource getSourceName() {
        return sourceName;
    }

    public void setSourceName(SyncSource sourceName) {
        this.sourceName = sourceName;
    }

    public Instant getLastCursorAt() {
        return lastCursorAt;
    }

    public void setLastCursorAt(Instant lastCursorAt) {
        this.lastCursorAt = lastCursorAt;
    }

    public Instant getLastSyncStartedAt() {
        return lastSyncStartedAt;
    }

    public void setLastSyncStartedAt(Instant lastSyncStartedAt) {
        this.lastSyncStartedAt = lastSyncStartedAt;
    }

    public Instant getLastSyncCompletedAt() {
        return lastSyncCompletedAt;
    }

    public void setLastSyncCompletedAt(Instant lastSyncCompletedAt) {
        this.lastSyncCompletedAt = lastSyncCompletedAt;
    }

    public SyncStatus getLastSyncStatus() {
        return lastSyncStatus;
    }

    public void setLastSyncStatus(SyncStatus lastSyncStatus) {
        this.lastSyncStatus = lastSyncStatus;
    }

    public int getRecordsSyncedLastRun() {
        return recordsSyncedLastRun;
    }

    public void setRecordsSyncedLastRun(int recordsSyncedLastRun) {
        this.recordsSyncedLastRun = recordsSyncedLastRun;
    }

    public long getTotalRecordsSynced() {
        return totalRecordsSynced;
    }

    public void setTotalRecordsSynced(long totalRecordsSynced) {
        this.totalRecordsSynced = totalRecordsSynced;
    }

    public String getLastErrorMessage() {
        return lastErrorMessage;
    }

    public void setLastErrorMessage(String lastErrorMessage) {
        this.lastErrorMessage = lastErrorMessage;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
