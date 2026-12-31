package com.taimoor.chat.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RateLimiterTest {

    @Test
    void allowsUpToCapacityThenRejects() {
        RateLimiter limiter = new RateLimiter();
        assertTrue(limiter.tryAcquire("user-a", 3));
        assertTrue(limiter.tryAcquire("user-a", 3));
        assertTrue(limiter.tryAcquire("user-a", 3));
        assertFalse(limiter.tryAcquire("user-a", 3));
    }

    @Test
    void bucketsAreIndependentPerKey() {
        RateLimiter limiter = new RateLimiter();
        assertTrue(limiter.tryAcquire("key-1", 1));
        assertFalse(limiter.tryAcquire("key-1", 1));
        assertTrue(limiter.tryAcquire("key-2", 1));
    }

    @Test
    void capacityOneAllowsExactlyOne() {
        RateLimiter limiter = new RateLimiter();
        assertTrue(limiter.tryAcquire("solo", 1));
        assertFalse(limiter.tryAcquire("solo", 1));
    }

    @Test
    void retryAfterIsZeroWhenTokensRemain() {
        RateLimiter limiter = new RateLimiter();
        limiter.tryAcquire("fresh", 5);
        assertEquals(0, limiter.retryAfterSeconds("fresh", 5));
    }

    @Test
    void retryAfterIsPositiveWhenBucketEmpty() {
        RateLimiter limiter = new RateLimiter();
        limiter.tryAcquire("empty", 2);
        limiter.tryAcquire("empty", 2);
        long retryAfter = limiter.retryAfterSeconds("empty", 2);
        assertTrue(retryAfter >= 1 && retryAfter <= 30,
                "expected 1-30s, got " + retryAfter);
    }

    @Test
    void retryAfterForUnknownKeyIsZero() {
        RateLimiter limiter = new RateLimiter();
        assertEquals(0, limiter.retryAfterSeconds("never-seen", 10));
    }

    @Test
    void bucketRefillsOverTime() throws InterruptedException {
        RateLimiter limiter = new RateLimiter();
        // 60 tokens/min refills about 1 token per second: drain a 60-token
        // bucket, wait a little over a second, and one token is back.
        for (int i = 0; i < 60; i++) {
            assertTrue(limiter.tryAcquire("refill", 60));
        }
        assertFalse(limiter.tryAcquire("refill", 60));
        Thread.sleep(1100);
        assertTrue(limiter.tryAcquire("refill", 60));
    }

    @Test
    void largeCapacityBurstIsAllowed() {
        RateLimiter limiter = new RateLimiter();
        for (int i = 0; i < 30; i++) {
            assertTrue(limiter.tryAcquire("burst", 30), "token " + (i + 1) + " should be allowed");
        }
        assertFalse(limiter.tryAcquire("burst", 30));
    }
}
