package com.taimoor.chat.service;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * In-memory token-bucket rate limiter. One bucket per key (for example a
 * username, or an API key + room). A bucket holds {@code capacity} tokens
 * and refills continuously at {@code capacity} tokens per minute; a request
 * consumes one token and is rejected when the bucket is empty.
 *
 * <p>Good enough for a single instance. A multi-instance deployment would
 * move this state to Redis — the interface is deliberately tiny so that
 * swap is a one-class change.</p>
 */
@Component
public class RateLimiter {

    private final Map<String, Bucket> buckets = new ConcurrentHashMap<>();

    /** Try to consume one token for {@code key}. Returns false when empty. */
    public boolean tryAcquire(String key, int capacity) {
        Bucket bucket = buckets.computeIfAbsent(key, k -> new Bucket(capacity));
        return bucket.tryConsume(capacity);
    }

    /** Seconds until at least one token is available for {@code key}. */
    public long retryAfterSeconds(String key, int capacity) {
        Bucket bucket = buckets.get(key);
        if (bucket == null) {
            return 0;
        }
        return bucket.retryAfterSeconds(capacity);
    }

    /** Visible for tests. */
    int bucketCount() {
        return buckets.size();
    }

    private static final class Bucket {
        private double tokens;
        private Instant lastRefill;

        Bucket(int capacity) {
            this.tokens = capacity;
            this.lastRefill = Instant.now();
        }

        synchronized boolean tryConsume(int capacity) {
            refill(capacity);
            if (tokens >= 1) {
                tokens -= 1;
                return true;
            }
            return false;
        }

        synchronized long retryAfterSeconds(int capacity) {
            refill(capacity);
            if (tokens >= 1) {
                return 0;
            }
            double missing = 1 - tokens;
            // capacity tokens per 60 seconds -> seconds per token
            return (long) Math.ceil(missing * 60.0 / capacity);
        }

        private void refill(int capacity) {
            Instant now = Instant.now();
            double seconds = Duration.between(lastRefill, now).toMillis() / 1000.0;
            if (seconds > 0) {
                tokens = Math.min(capacity, tokens + seconds * capacity / 60.0);
                lastRefill = now;
            }
        }
    }
}
