package com.elsyah.tech.javara.middleware.security;

import java.time.Duration;
import java.util.HashSet;
import java.util.Set;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * ServiceAuthProperties is a record for holding service authentication configuration properties.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-30
 * @contact: https://www.linkedin.com/in/elmansyah
 */
@ConfigurationProperties(prefix = "app.security.service-auth")
public record ServiceAuthProperties(
        Boolean enabled,
        Duration accessTokenTtl,
        Set<String> allowedScopes,
        Boolean writeScopeEnabled) {
    public ServiceAuthProperties {
        enabled = enabled == null ? true : enabled;
        accessTokenTtl = accessTokenTtl == null ? Duration.ofMinutes(5) : accessTokenTtl;
        writeScopeEnabled = writeScopeEnabled != null && writeScopeEnabled;

        Set<String> effectiveScopes = new HashSet<>(allowedScopes == null || allowedScopes.isEmpty()
                ? Set.of("service.read")
                : allowedScopes);
        if (writeScopeEnabled) {
            effectiveScopes.add("service.write");
        } else {
            effectiveScopes.remove("service.write");
        }
        allowedScopes = Set.copyOf(effectiveScopes);

        if (accessTokenTtl.isZero()
                || accessTokenTtl.isNegative()
                || accessTokenTtl.compareTo(Duration.ofHours(1)) > 0) {
            throw new IllegalArgumentException(
                    "Service access-token-ttl must be greater than zero and at most 1 hour");
        }
        if (allowedScopes.stream().anyMatch(scope ->
                scope == null || !scope.matches("[A-Za-z0-9._:-]{1,100}"))) {
            throw new IllegalArgumentException("Service auth scopes must be valid OAuth scope names");
        }
    }
}
