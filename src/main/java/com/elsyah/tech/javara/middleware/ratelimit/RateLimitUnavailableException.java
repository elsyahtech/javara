package com.elsyah.tech.javara.middleware.ratelimit;

/**
 * RateLimitUnavailableException is thrown when the rate limiting service is temporarily unavailable.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-30
 * @contact: https://www.linkedin.com/in/elmansyah
 */
public class RateLimitUnavailableException extends RuntimeException {
    public RateLimitUnavailableException(Throwable cause) {
        super("Rate limiting is temporarily unavailable", cause);
    }
}

