package com.kpr.pip.ratelimit;

/**
 * Rate-limit policy tiers evaluated per HTTP method and route pattern.
 */
public enum RateLimitTier {
    STANDARD,
    STRICT,
    BYPASS
}
