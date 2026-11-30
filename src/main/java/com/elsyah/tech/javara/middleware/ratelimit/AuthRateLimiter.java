package com.elsyah.tech.javara.middleware.ratelimit;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;

import com.elsyah.tech.javara.middleware.store.RedisRateLimitStore;
import com.elsyah.tech.javara.middleware.tenancy.TenantContextHolder;

/**
 * AuthRateLimiter is a rate limiter for authentication endpoints.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-30
 * @contact: https://www.linkedin.com/in/elmansyah
 */
@Component
@ConditionalOnProperty(
        prefix = "app.features",
        name = "rate-limiting",
        havingValue = "true",
        matchIfMissing = true)
@ConditionalOnProperty(
        prefix = "app.features",
        name = "auth-api",
        havingValue = "true",
        matchIfMissing = true)
public class AuthRateLimiter {
    private final RedisRateLimitStore store;

    public AuthRateLimiter(RedisRateLimitStore store) {
        this.store = store;
    }

    public void checkAllowed(String clientIp, RateLimitSettings settings) {
        if (clientIp == null || clientIp.isBlank()) {
            throw new IllegalArgumentException("Client IP must not be blank");
        }
        if (settings == null) {
            throw new IllegalArgumentException("Rate limit settings must not be null");
        }

        long retryAfterMillis;
        try {
            String tenantScope = TenantContextHolder.current()
                    .map(context -> ":tenant:" + context.tenantId())
                    .orElse("");
            String key = settings.keyPrefix() + tenantScope + ":ip:" + hash(clientIp);
            retryAfterMillis = store.incrementAndGetRetryAfterMillis(
                    key,
                    settings.maxRequests(),
                    settings.window());
        } catch (DataAccessException | IllegalStateException exception) {
            throw new RateLimitUnavailableException(exception);
        }

        if (retryAfterMillis > 0) {
            throw new RateLimitExceededException(retryAfterMillis);
        }
    }

    private static String hash(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }
}
