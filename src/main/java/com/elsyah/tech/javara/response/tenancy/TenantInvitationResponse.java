package com.elsyah.tech.javara.response.tenancy;

import java.time.Instant;
import java.util.UUID;

/**
 * Record for representing the response to a tenant invitation request.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-29
 * @contact: https://www.linkedin.com/in/elmansyah
 */
public record TenantInvitationResponse(
        UUID id,
        String email,
        String roleKey,
        Instant expiresAt) {}
