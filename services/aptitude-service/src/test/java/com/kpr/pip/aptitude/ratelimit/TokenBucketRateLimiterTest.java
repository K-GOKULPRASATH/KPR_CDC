package com.kpr.pip.aptitude.ratelimit;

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
    void tryConsume_defaultStrictCapacityIs30AndRejects31stRequest() {
        RateLimitProperties props = new RateLimitProperties();
        assertThat(props.strict().capacity()).isEqualTo(30L);
        assertThat(props.standard().capacity()).isEqualTo(120L);
        assertThat(props.trustForwardedHeaders()).isFalse();

        MutableTime time = new MutableTime(1_700_000_000L);
        TokenBucketRateLimiter limiter = new TokenBucketRateLimiter(props, time.clock(), time::nanos);

        for (int i = 0; i < 30; i++) {
            RateLimitDecision decision = limiter.tryConsume(RateLimitTier.STRICT, "user:student-1");
            assertThat(decision.allowed()).isTrue();
            assertThat(decision.limit()).isEqualTo(30L);
            assertThat(decision.remaining()).isEqualTo(29L - i);
        }

        RateLimitDecision rejected = limiter.tryConsume(RateLimitTier.STRICT, "user:student-1");
        assertThat(rejected.allowed()).isFalse();
        assertThat(rejected.remaining()).isZero();
        assertThat(rejected.retryAfterSeconds()).isGreaterThanOrEqualTo(1L);
        assertThat(rejected.resetEpochSeconds()).isEqualTo(1_700_000_000L + rejected.retryAfterSeconds());
    }

    @Test
    void tryConsume_fractionalRefillAndTtlAndMaxBucketsEviction() {
        RateLimitProperties props = new RateLimitProperties();
        props.setMaxBuckets(64);
        props.setBucketTtlSeconds(10L);
        props.setStrict(new RateLimitProperties.TierSettings(2L, 2L, 60L));
        MutableTime time = new MutableTime(1_700_000_000L);
        TokenBucketRateLimiter limiter = new TokenBucketRateLimiter(props, time.clock(), time::nanos);

        assertThat(limiter.tryConsume(RateLimitTier.STRICT, "k1").allowed()).isTrue();
        assertThat(limiter.tryConsume(RateLimitTier.STRICT, "k1").allowed()).isTrue();
        assertThat(limiter.tryConsume(RateLimitTier.STRICT, "k1").allowed()).isFalse();

        time.advanceSeconds(30L);
        assertThat(limiter.tryConsume(RateLimitTier.STRICT, "k1").allowed()).isTrue();

        // Fill beyond maxBuckets=64 and verify hard ceiling
        for (int i = 0; i < 80; i++) {
            time.advanceMillis(5L);
            limiter.tryConsume(RateLimitTier.STANDARD, "client:" + i);
        }
        assertThat(limiter.bucketCount()).isLessThanOrEqualTo(64);

        // Advance past TTL=10s and sweep via 256 acquisitions
        time.advanceSeconds(11L);
        for (int i = 0; i < 256; i++) {
            limiter.tryConsume(RateLimitTier.STANDARD, "survivor");
        }
        assertThat(limiter.bucketCount()).isEqualTo(1);
    }

    @Test
    void propertiesValidation_rejectsInvalidBounds() {
        RateLimitProperties props = new RateLimitProperties();
        assertThatThrownBy(() -> props.setMaxBuckets(32)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> props.setBucketTtlSeconds(5L)).isInstanceOf(IllegalArgumentException.class);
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
