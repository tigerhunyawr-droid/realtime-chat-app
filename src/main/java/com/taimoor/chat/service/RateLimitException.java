package com.taimoor.chat.service;

public class RateLimitException extends ChatException {
    private final long retryAfterSeconds;

    public RateLimitException(long retryAfterSeconds) {
        super(429, "Rate limit exceeded. Try again in " + retryAfterSeconds + " seconds.");
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public long getRetryAfterSeconds() { return retryAfterSeconds; }
}
