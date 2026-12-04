package com.kpr.pip.analytics.ratelimit;

/**
 * Immutable outcome of a token-bucket acquisition attempt.
 */
public record RateLimitDecision(
    boolean allowed,
    long limit,
    long remaining,
    long resetEpochSeconds,
    long retryAfterSeconds
) {
}
