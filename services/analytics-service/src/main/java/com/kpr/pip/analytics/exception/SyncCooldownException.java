package com.kpr.pip.analytics.exception;

import org.springframework.http.HttpStatus;

public class SyncCooldownException extends AnalyticsException {

    private final long retryAfterSeconds;

    public SyncCooldownException(long retryAfterSeconds, String detail) {
        super(HttpStatus.TOO_MANY_REQUESTS, "sync-cooldown-active", "Sync Cooldown Active", "SYNC_COOLDOWN_ACTIVE", detail);
        this.retryAfterSeconds = Math.max(1L, retryAfterSeconds);
    }

    public long getRetryAfterSeconds() {
        return retryAfterSeconds;
    }
}
