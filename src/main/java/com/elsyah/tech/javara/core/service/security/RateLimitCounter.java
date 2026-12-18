package com.elsyah.tech.javara.core.service.security;

import java.time.Duration;

public interface RateLimitCounter {
	Decision consume(String key, int maxRequests, Duration window);

	record Decision(boolean allowed, long retryAfterSeconds) {
	}
}
