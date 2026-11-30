package com.elsyah.tech.javara.response.tenancy;

import java.util.UUID;

/**
 * Record for representing the response to a tenant invitation acceptance request.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-29
 * @contact: https://www.linkedin.com/in/elmansyah
 */
public record TenantInvitationAcceptanceResponse(
        UUID userId,
        String email,
        UUID tenantId,
        String tenantKey) {}
