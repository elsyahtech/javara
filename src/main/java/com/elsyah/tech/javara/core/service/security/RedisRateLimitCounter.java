package com.elsyah.tech.javara.core.service.security;

import java.time.Duration;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.dao.DataAccessResourceFailureException;

public class RedisRateLimitCounter implements RateLimitCounter {
	private static final String COUNTER_PREFIX = "javara:rate-limit:";
	private static final DefaultRedisScript<Long> INCREMENT_WITH_TTL = new DefaultRedisScript<>("""
			local current = redis.call('INCR', KEYS[1])
			if current == 1 then
				redis.call('PEXPIRE', KEYS[1], ARGV[1])
			end
			if current <= tonumber(ARGV[2]) then
				return 0
			end
			local ttl = redis.call('PTTL', KEYS[1])
			return math.max(1, math.ceil(ttl / 1000))
			""", Long.class);

	private final StringRedisTemplate redisTemplate;

	public RedisRateLimitCounter(StringRedisTemplate redisTemplate) {
		this.redisTemplate = redisTemplate;
	}

	@Override
	public Decision consume(String key, int maxRequests, Duration window) {
		Long count = redisTemplate.execute(
				INCREMENT_WITH_TTL,
				java.util.List.of(COUNTER_PREFIX + key),
				Long.toString(window.toMillis()),
				Integer.toString(maxRequests));
		if (count == null || count < 0) {
			throw new DataAccessResourceFailureException(
					"Rate-limit Redis script returned an invalid counter result");
		}
		return new Decision(count == 0, count);
	}
}
