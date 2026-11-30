package com.elsyah.tech.javara.middleware.ratelimit;

import java.time.Duration;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * SessionReauthRateLimitProperties holds the rate limit configuration for session re-authentication endpoints.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-30
 * @contact: https://www.linkedin.com/in/elmansyah
 */
@Validated
@ConfigurationProperties(prefix = "app.middleware.rate-limit.session-reauth")
public record SessionReauthRateLimitProperties(
        @Min(1) @DefaultValue("5") int maxRequests,
        @NotNull @DefaultValue("15m") Duration window,
        @NotBlank @DefaultValue("javara:session-reauth") String keyPrefix,
        @DefaultValue("true") boolean enabled) implements RateLimitSettings {
    public SessionReauthRateLimitProperties {
        if (window != null && (window.isZero() || window.isNegative()
                || window.toMillis() < 1)) {
            throw new IllegalArgumentException("Session re-authentication rate limit window must be positive");
        }
    }
}
