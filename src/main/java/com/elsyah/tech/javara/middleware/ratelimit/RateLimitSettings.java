package com.elsyah.tech.javara.middleware.ratelimit;

import java.time.Duration;

/**
 * RateLimitSettings defines the contract for rate limit configurations.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-30
 * @contact: https://www.linkedin.com/in/elmansyah
 */
public interface RateLimitSettings {
    int maxRequests();

    Duration window();

    String keyPrefix();

    boolean enabled();
}
