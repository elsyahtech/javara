package com.elsyah.tech.javara.middleware.ratelimit;

/**
 * RateLimitExceededException is thrown when the request rate limit is exceeded.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-30
 * @contact: https://www.linkedin.com/in/elmansyah
 */
public class RateLimitExceededException extends RuntimeException {
    private final long retryAfterSeconds;

    public RateLimitExceededException(long retryAfterMillis) {
        super("Request rate limit exceeded");
        this.retryAfterSeconds = Math.max(1, 1 + (retryAfterMillis - 1) / 1000);
    }

    public long getRetryAfterSeconds() {
        return retryAfterSeconds;
    }
}


