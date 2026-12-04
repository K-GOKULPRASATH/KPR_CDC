package com.kpr.pip.analytics.ratelimit;

import java.time.Clock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.LongSupplier;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Thread-safe, pure-Java 21 token-bucket rate limiter with continuous fractional refill
 * and bounded memory eviction suitable for 512 MB Render containers.
 */
@Component
public class TokenBucketRateLimiter {

    private static final long SWEEP_INTERVAL_MASK = 255L;

    private final RateLimitProperties properties;
    private final Clock clock;
    private final LongSupplier nanoClock;
    private final ConcurrentHashMap<String, BucketState> buckets = new ConcurrentHashMap<>();
    private final AtomicLong acquisitions = new AtomicLong(0L);
    private final AtomicBoolean evicting = new AtomicBoolean(false);

    @Autowired
    public TokenBucketRateLimiter(RateLimitProperties properties) {
        this(properties, Clock.systemUTC(), System::nanoTime);
    }

    public TokenBucketRateLimiter(RateLimitProperties properties, Clock clock, LongSupplier nanoClock) {
        this.properties = Objects.requireNonNull(properties, "properties must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
        this.nanoClock = Objects.requireNonNull(nanoClock, "nanoClock must not be null");
    }

    /**
     * Attempts to consume one token for the given policy tier and client key.
     */
    public RateLimitDecision tryConsume(RateLimitTier tier, String clientKey) {
        Objects.requireNonNull(tier, "tier must not be null");
        Objects.requireNonNull(clientKey, "clientKey must not be null");

        long nowEpochSeconds = clock.instant().getEpochSecond();
        if (tier == RateLimitTier.BYPASS) {
            return new RateLimitDecision(true, 0L, 0L, nowEpochSeconds, 0L);
        }

        RateLimitProperties.TierSettings settings = tier == RateLimitTier.STRICT
            ? properties.strict()
            : properties.standard();

        String mapKey = tier.name() + ":" + clientKey;
        long nowNanos = nanoClock.getAsLong();

        BucketState bucket = buckets.computeIfAbsent(mapKey, ignored -> new BucketState(settings.capacity(), nowNanos));
        RateLimitDecision decision;
        synchronized (bucket) {
            double refillPerSecond = (double) settings.refillTokens() / settings.refillPeriodSeconds();
            double refillPerNano = (double) settings.refillTokens()
                / TimeUnit.SECONDS.toNanos(settings.refillPeriodSeconds());
            long elapsedNanos = Math.max(0L, nowNanos - bucket.lastRefillNanos);
            double updated = Math.min(settings.capacity(), bucket.tokens + elapsedNanos * refillPerNano);

            bucket.lastRefillNanos = nowNanos;
            bucket.lastAccessNanos = nowNanos;

            if (updated >= 1.0d) {
                bucket.tokens = updated - 1.0d;
                long remaining = (long) Math.floor(bucket.tokens);
                double deficit = settings.capacity() - bucket.tokens;
                long secondsToFull = deficit <= 0.0d ? 0L : (long) Math.ceil(deficit / refillPerSecond);
                long resetEpochSeconds = nowEpochSeconds + secondsToFull;
                decision = new RateLimitDecision(true, settings.capacity(), remaining, resetEpochSeconds, 0L);
            } else {
                bucket.tokens = updated;
                long retryAfterSeconds = Math.max(1L, (long) Math.ceil((1.0d - updated) / refillPerSecond));
                long resetEpochSeconds = nowEpochSeconds + retryAfterSeconds;
                decision = new RateLimitDecision(false, settings.capacity(), 0L, resetEpochSeconds, retryAfterSeconds);
            }
        }

        long count = acquisitions.incrementAndGet();
        if ((count & SWEEP_INTERVAL_MASK) == 0L || buckets.size() > properties.maxBuckets()) {
            evictIfNeeded(nowNanos);
        }

        return decision;
    }

    public int bucketCount() {
        return buckets.size();
    }

    private void evictIfNeeded(long nowNanos) {
        if (!evicting.compareAndSet(false, true)) {
            return;
        }
        try {
            runEvictionPass(nowNanos);
        } finally {
            evicting.set(false);
        }
        if (buckets.size() > properties.maxBuckets() && evicting.compareAndSet(false, true)) {
            try {
                runEvictionPass(nanoClock.getAsLong());
            } finally {
                evicting.set(false);
            }
        }
    }

    private void runEvictionPass(long nowNanos) {
        long ttlNanos = TimeUnit.SECONDS.toNanos(properties.bucketTtlSeconds());
        buckets.entrySet().removeIf(entry -> (nowNanos - entry.getValue().lastAccessNanos) >= ttlNanos);

        if (buckets.size() > properties.maxBuckets()) {
            List<BucketSnapshot> snapshot = new ArrayList<>(buckets.size());
            for (Map.Entry<String, BucketState> entry : buckets.entrySet()) {
                BucketState state = entry.getValue();
                snapshot.add(new BucketSnapshot(entry.getKey(), state, state.lastAccessNanos));
            }
            snapshot.sort(Comparator.comparingLong(BucketSnapshot::lastAccessNanos));
            for (BucketSnapshot item : snapshot) {
                if (buckets.size() <= properties.maxBuckets()) {
                    break;
                }
                buckets.remove(item.key(), item.state());
            }
        }
    }

    private record BucketSnapshot(String key, BucketState state, long lastAccessNanos) {
    }

    private static final class BucketState {
        private double tokens;
        private long lastRefillNanos;
        private volatile long lastAccessNanos;

        private BucketState(double initialTokens, long nowNanos) {
            this.tokens = initialTokens;
            this.lastRefillNanos = nowNanos;
            this.lastAccessNanos = nowNanos;
        }
    }
}
