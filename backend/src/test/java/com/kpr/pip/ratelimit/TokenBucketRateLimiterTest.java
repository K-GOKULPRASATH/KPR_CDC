package com.kpr.pip.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class TokenBucketRateLimiterTest {

    @Test
    void tryConsume_allowsUpToCapacityAndRejectsExcessWithRetryHeaders() {
        RateLimitProperties props = propertiesWith(4L, 2L, 60L, 64, 60L);
        MutableTime time = new MutableTime(1_700_000_000L);
        TokenBucketRateLimiter limiter = new TokenBucketRateLimiter(props, time.clock(), time::nanos);

        RateLimitDecision first = limiter.tryConsume(RateLimitTier.STRICT, "ip:10.0.0.1");
        RateLimitDecision second = limiter.tryConsume(RateLimitTier.STRICT, "ip:10.0.0.1");
        RateLimitDecision third = limiter.tryConsume(RateLimitTier.STRICT, "ip:10.0.0.1");
        RateLimitDecision fourth = limiter.tryConsume(RateLimitTier.STRICT, "ip:10.0.0.1");
        RateLimitDecision fifth = limiter.tryConsume(RateLimitTier.STRICT, "ip:10.0.0.1");

        assertThat(first.allowed()).isTrue();
        assertThat(first.limit()).isEqualTo(4L);
        assertThat(first.remaining()).isEqualTo(3L);
        assertThat(first.retryAfterSeconds()).isZero();
        assertThat(first.resetEpochSeconds()).isEqualTo(1_700_000_030L);

        assertThat(second.allowed()).isTrue();
        assertThat(second.remaining()).isEqualTo(2L);

        assertThat(third.allowed()).isTrue();
        assertThat(third.remaining()).isEqualTo(1L);

        assertThat(fourth.allowed()).isTrue();
        assertThat(fourth.remaining()).isZero();
        assertThat(fourth.resetEpochSeconds()).isEqualTo(1_700_000_120L);

        assertThat(fifth.allowed()).isFalse();
        assertThat(fifth.limit()).isEqualTo(4L);
        assertThat(fifth.remaining()).isZero();
        assertThat(fifth.retryAfterSeconds()).isEqualTo(30L);
        assertThat(fifth.resetEpochSeconds()).isEqualTo(1_700_000_030L);
    }

    @Test
    void tryConsume_fractionalRefillRestoresTokensProportionallyOverTime() {
        RateLimitProperties props = propertiesWith(2L, 2L, 60L, 64, 60L);
        MutableTime time = new MutableTime(1_700_000_000L);
        TokenBucketRateLimiter limiter = new TokenBucketRateLimiter(props, time.clock(), time::nanos);

        assertThat(limiter.tryConsume(RateLimitTier.STRICT, "user:u1").allowed()).isTrue();
        assertThat(limiter.tryConsume(RateLimitTier.STRICT, "user:u1").allowed()).isTrue();

        // Exhausted at t=0 -> 1 token per 30s
        RateLimitDecision rejectedAtZero = limiter.tryConsume(RateLimitTier.STRICT, "user:u1");
        assertThat(rejectedAtZero.allowed()).isFalse();
        assertThat(rejectedAtZero.retryAfterSeconds()).isEqualTo(30L);

        // Advance 15 seconds -> 0.5 token accumulated, still rejected with retryAfterSeconds=15
        time.advanceSeconds(15L);
        RateLimitDecision rejectedAt15 = limiter.tryConsume(RateLimitTier.STRICT, "user:u1");
        assertThat(rejectedAt15.allowed()).isFalse();
        assertThat(rejectedAt15.retryAfterSeconds()).isEqualTo(15L);

        // Advance another 15 seconds -> total 30s -> 1.0 token available
        time.advanceSeconds(15L);
        RateLimitDecision allowedAt30 = limiter.tryConsume(RateLimitTier.STRICT, "user:u1");
        assertThat(allowedAt30.allowed()).isTrue();
        assertThat(allowedAt30.remaining()).isZero();

        // Advance 120 seconds -> capped at capacity (2), never overflows
        time.advanceSeconds(120L);
        RateLimitDecision afterFullRefill = limiter.tryConsume(RateLimitTier.STRICT, "user:u1");
        assertThat(afterFullRefill.allowed()).isTrue();
        assertThat(afterFullRefill.remaining()).isEqualTo(1L);
    }

    @Test
    void tryConsume_isolatesTiersAndBypassesBypassTier() {
        RateLimitProperties props = propertiesWith(1L, 1L, 60L, 64, 60L);
        props.getStandard().setCapacity(5L);
        props.getStandard().setRefillTokens(5L);
        MutableTime time = new MutableTime(1_700_000_000L);
        TokenBucketRateLimiter limiter = new TokenBucketRateLimiter(props, time.clock(), time::nanos);

        assertThat(limiter.tryConsume(RateLimitTier.STRICT, "ip:10.0.0.2").allowed()).isTrue();
        assertThat(limiter.tryConsume(RateLimitTier.STRICT, "ip:10.0.0.2").allowed()).isFalse();

        // Same client key on STANDARD tier still has full budget
        RateLimitDecision standardDecision = limiter.tryConsume(RateLimitTier.STANDARD, "ip:10.0.0.2");
        assertThat(standardDecision.allowed()).isTrue();
        assertThat(standardDecision.limit()).isEqualTo(5L);
        assertThat(standardDecision.remaining()).isEqualTo(4L);

        // BYPASS never allocates a bucket or blocks
        RateLimitDecision bypassDecision = limiter.tryConsume(RateLimitTier.BYPASS, "ip:10.0.0.2");
        assertThat(bypassDecision.allowed()).isTrue();
        assertThat(bypassDecision.limit()).isZero();
        assertThat(limiter.bucketCount()).isEqualTo(2);
    }

    @Test
    void tryConsume_enforcesMaxBucketsHardCeilingEvictingOldest() {
        RateLimitProperties props = propertiesWith(5L, 5L, 60L, 64, 300L);
        MutableTime time = new MutableTime(1_700_000_000L);
        TokenBucketRateLimiter limiter = new TokenBucketRateLimiter(props, time.clock(), time::nanos);

        for (int i = 0; i < 80; i++) {
            time.advanceMillis(10L);
            RateLimitDecision decision = limiter.tryConsume(RateLimitTier.STRICT, "ip:10.0.0." + i);
            assertThat(decision.allowed()).isTrue();
        }

        assertThat(limiter.bucketCount()).isLessThanOrEqualTo(64);
    }

    @Test
    void tryConsume_evictsExpiredBucketsOnPeriodicTtlSweep() {
        RateLimitProperties props = propertiesWith(5L, 5L, 60L, 128, 10L);
        MutableTime time = new MutableTime(1_700_000_000L);
        TokenBucketRateLimiter limiter = new TokenBucketRateLimiter(props, time.clock(), time::nanos);

        for (int i = 0; i < 10; i++) {
            limiter.tryConsume(RateLimitTier.STRICT, "stale:" + i);
        }
        assertThat(limiter.bucketCount()).isEqualTo(10);

        // Advance past 10s TTL, then trigger periodic sweep (every 256 acquisitions)
        time.advanceSeconds(11L);
        for (int i = 0; i < 246; i++) {
            limiter.tryConsume(RateLimitTier.STANDARD, "active");
        }

        assertThat(limiter.bucketCount()).isEqualTo(1);
    }

    @Test
    void propertiesValidation_rejectsOutOfBoundsThresholds() {
        RateLimitProperties props = new RateLimitProperties();
        assertThatThrownBy(() -> props.setMaxBuckets(63)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> props.setBucketTtlSeconds(9L)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> props.getStrict().setCapacity(0L)).isInstanceOf(IllegalArgumentException.class);
    }

    private static RateLimitProperties propertiesWith(
        long strictCap,
        long strictRefillTokens,
        long strictPeriodSeconds,
        int maxBuckets,
        long ttlSeconds
    ) {
        RateLimitProperties props = new RateLimitProperties();
        props.setEnabled(true);
        props.setMaxBuckets(maxBuckets);
        props.setBucketTtlSeconds(ttlSeconds);
        props.setStrict(new RateLimitProperties.TierSettings(strictCap, strictRefillTokens, strictPeriodSeconds));
        props.setStandard(new RateLimitProperties.TierSettings(120L, 120L, 60L));
        return props;
    }

    private static final class MutableTime {
        private final AtomicLong epochSeconds;
        private final AtomicLong nanos = new AtomicLong(1_000_000_000_000L);

        private MutableTime(long initialEpochSeconds) {
            this.epochSeconds = new AtomicLong(initialEpochSeconds);
        }

        private Clock clock() {
            return new Clock() {
                @Override
                public ZoneOffset getZone() {
                    return ZoneOffset.UTC;
                }

                @Override
                public Clock withZone(java.time.ZoneId zone) {
                    return this;
                }

                @Override
                public Instant instant() {
                    return Instant.ofEpochSecond(epochSeconds.get());
                }
            };
        }

        private long nanos() {
            return nanos.get();
        }

        private void advanceSeconds(long seconds) {
            epochSeconds.addAndGet(seconds);
            nanos.addAndGet(TimeUnit.SECONDS.toNanos(seconds));
        }

        private void advanceMillis(long millis) {
            nanos.addAndGet(TimeUnit.MILLISECONDS.toNanos(millis));
        }
    }
}
