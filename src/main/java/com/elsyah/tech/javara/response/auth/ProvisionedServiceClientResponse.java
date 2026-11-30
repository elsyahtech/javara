package com.elsyah.tech.javara.response.auth;

import java.time.Instant;
import java.util.Set;

/**
 * Record for representing the response to a provisioned service client.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-29
 * @contact: https://www.linkedin.com/in/elmansyah
 */
public record ProvisionedServiceClientResponse(
        String clientId,
        String clientSecret,
        String name,
        Set<String> scopes,
        Instant createdAt) {
}
