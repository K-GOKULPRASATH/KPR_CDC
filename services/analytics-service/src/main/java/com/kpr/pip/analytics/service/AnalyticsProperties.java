package com.kpr.pip.analytics.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Runtime configuration properties for upstream sync, readiness freshness, and CSV exports.
 */
@Component
public class AnalyticsProperties {

    private final String internalApiKey;
    private final String authServiceUrl;
    private final String aptitudeServiceUrl;
    private final String compilerServiceUrl;
    private final int connectTimeoutMs;
    private final int readTimeoutMs;
    private final long cooldownSeconds;
    private final int staleAfterMinutes;
    private final int syncPageSize;
    private final boolean scheduledSyncEnabled;
    private final int maxExportRows;

    public AnalyticsProperties(
        @Value("${app.internal.api-key:}") String internalApiKey,
        @Value("${analytics.upstream.auth-url:http://localhost:8081}") String authServiceUrl,
        @Value("${analytics.upstream.aptitude-url:http://localhost:8082}") String aptitudeServiceUrl,
        @Value("${analytics.upstream.compiler-url:http://localhost:8083}") String compilerServiceUrl,
        @Value("${analytics.upstream.connect-timeout-ms:5000}") int connectTimeoutMs,
        @Value("${analytics.upstream.read-timeout-ms:15000}") int readTimeoutMs,
        @Value("${analytics.sync.cooldown-seconds:60}") long cooldownSeconds,
        @Value("${analytics.sync.stale-after-minutes:30}") int staleAfterMinutes,
        @Value("${analytics.sync.page-size:200}") int syncPageSize,
        @Value("${analytics.sync.scheduled-enabled:false}") boolean scheduledSyncEnabled,
        @Value("${analytics.export.max-rows:10000}") int maxExportRows
    ) {
        this.internalApiKey = internalApiKey != null ? internalApiKey.trim() : "";
        this.authServiceUrl = trimTrailingSlashes(authServiceUrl);
        this.aptitudeServiceUrl = trimTrailingSlashes(aptitudeServiceUrl);
        this.compilerServiceUrl = trimTrailingSlashes(compilerServiceUrl);
        this.connectTimeoutMs = Math.max(500, connectTimeoutMs);
        this.readTimeoutMs = Math.max(1000, readTimeoutMs);
        this.cooldownSeconds = Math.max(0L, cooldownSeconds);
        this.staleAfterMinutes = Math.max(1, staleAfterMinutes);
        this.syncPageSize = Math.min(500, Math.max(10, syncPageSize));
        this.scheduledSyncEnabled = scheduledSyncEnabled;
        this.maxExportRows = Math.max(1, maxExportRows);
    }

    private static String trimTrailingSlashes(String url) {
        if (url == null) {
            return "";
        }
        String trimmed = url.trim();
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed;
    }

    public String getInternalApiKey() {
        return internalApiKey;
    }

    public String getAuthServiceUrl() {
        return authServiceUrl;
    }

    public String getAptitudeServiceUrl() {
        return aptitudeServiceUrl;
    }

    public String getCompilerServiceUrl() {
        return compilerServiceUrl;
    }

    public int getConnectTimeoutMs() {
        return connectTimeoutMs;
    }

    public int getReadTimeoutMs() {
        return readTimeoutMs;
    }

    public long getCooldownSeconds() {
        return cooldownSeconds;
    }

    public int getStaleAfterMinutes() {
        return staleAfterMinutes;
    }

    public int getSyncPageSize() {
        return syncPageSize;
    }

    public boolean isScheduledSyncEnabled() {
        return scheduledSyncEnabled;
    }

    public int getMaxExportRows() {
        return maxExportRows;
    }
}
