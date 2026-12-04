package com.kpr.pip.analytics.ratelimit;

import jakarta.annotation.PostConstruct;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Configuration properties for in-house token-bucket rate limiting ({@code kpr.rate-limit.*}).
 */
@Validated
@ConfigurationProperties(prefix = "kpr.rate-limit")
public class RateLimitProperties {

    private boolean enabled = true;
    private boolean trustForwardedHeaders = false;

    @Min(64)
    private int maxBuckets = 10_000;

    @Min(10)
    private long bucketTtlSeconds = 300L;

    @Valid
    @NotNull
    private TierSettings standard = new TierSettings(120L, 120L, 60L);

    @Valid
    @NotNull
    private TierSettings strict = new TierSettings(10L, 10L, 60L);

    @PostConstruct
    public void validate() {
        if (maxBuckets < 64) {
            throw new IllegalArgumentException("kpr.rate-limit.max-buckets must be >= 64.");
        }
        if (bucketTtlSeconds < 10L) {
            throw new IllegalArgumentException("kpr.rate-limit.bucket-ttl-seconds must be >= 10.");
        }
        if (standard == null) {
            throw new IllegalArgumentException("kpr.rate-limit.standard must not be null.");
        }
        if (strict == null) {
            throw new IllegalArgumentException("kpr.rate-limit.strict must not be null.");
        }
        standard.validate("standard");
        strict.validate("strict");
    }

    public boolean enabled() {
        return enabled;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean trustForwardedHeaders() {
        return trustForwardedHeaders;
    }

    public boolean isTrustForwardedHeaders() {
        return trustForwardedHeaders;
    }

    public void setTrustForwardedHeaders(boolean trustForwardedHeaders) {
        this.trustForwardedHeaders = trustForwardedHeaders;
    }

    public int maxBuckets() {
        return maxBuckets;
    }

    public int getMaxBuckets() {
        return maxBuckets;
    }

    public void setMaxBuckets(int maxBuckets) {
        if (maxBuckets < 64) {
            throw new IllegalArgumentException("kpr.rate-limit.max-buckets must be >= 64.");
        }
        this.maxBuckets = maxBuckets;
    }

    public long bucketTtlSeconds() {
        return bucketTtlSeconds;
    }

    public long getBucketTtlSeconds() {
        return bucketTtlSeconds;
    }

    public void setBucketTtlSeconds(long bucketTtlSeconds) {
        if (bucketTtlSeconds < 10L) {
            throw new IllegalArgumentException("kpr.rate-limit.bucket-ttl-seconds must be >= 10.");
        }
        this.bucketTtlSeconds = bucketTtlSeconds;
    }

    public TierSettings standard() {
        return standard;
    }

    public TierSettings getStandard() {
        return standard;
    }

    public void setStandard(TierSettings standard) {
        if (standard == null) {
            throw new IllegalArgumentException("kpr.rate-limit.standard must not be null.");
        }
        this.standard = standard;
    }

    public TierSettings strict() {
        return strict;
    }

    public TierSettings getStrict() {
        return strict;
    }

    public void setStrict(TierSettings strict) {
        if (strict == null) {
            throw new IllegalArgumentException("kpr.rate-limit.strict must not be null.");
        }
        this.strict = strict;
    }

    /**
     * Token-bucket capacity and refill rate for a single policy tier.
     */
    public static class TierSettings {

        @Min(1)
        private long capacity;

        @Min(1)
        private long refillTokens;

        @Min(1)
        private long refillPeriodSeconds;

        public TierSettings() {
            this(120L, 120L, 60L);
        }

        public TierSettings(long capacity, long refillTokens, long refillPeriodSeconds) {
            setCapacity(capacity);
            setRefillTokens(refillTokens);
            setRefillPeriodSeconds(refillPeriodSeconds);
        }

        public void validate(String tierName) {
            if (capacity < 1L) {
                throw new IllegalArgumentException("kpr.rate-limit." + tierName + ".capacity must be >= 1.");
            }
            if (refillTokens < 1L) {
                throw new IllegalArgumentException("kpr.rate-limit." + tierName + ".refill-tokens must be >= 1.");
            }
            if (refillPeriodSeconds < 1L) {
                throw new IllegalArgumentException("kpr.rate-limit." + tierName + ".refill-period-seconds must be >= 1.");
            }
        }

        public long capacity() {
            return capacity;
        }

        public long getCapacity() {
            return capacity;
        }

        public void setCapacity(long capacity) {
            if (capacity < 1L) {
                throw new IllegalArgumentException("capacity must be >= 1.");
            }
            this.capacity = capacity;
        }

        public long refillTokens() {
            return refillTokens;
        }

        public long getRefillTokens() {
            return refillTokens;
        }

        public void setRefillTokens(long refillTokens) {
            if (refillTokens < 1L) {
                throw new IllegalArgumentException("refillTokens must be >= 1.");
            }
            this.refillTokens = refillTokens;
        }

        public long refillPeriodSeconds() {
            return refillPeriodSeconds;
        }

        public long getRefillPeriodSeconds() {
            return refillPeriodSeconds;
        }

        public void setRefillPeriodSeconds(long refillPeriodSeconds) {
            if (refillPeriodSeconds < 1L) {
                throw new IllegalArgumentException("refillPeriodSeconds must be >= 1.");
            }
            this.refillPeriodSeconds = refillPeriodSeconds;
        }
    }
}
