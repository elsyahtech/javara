package com.elsyah.tech.javara.response.user;

import java.time.Instant;
import java.util.UUID;

/**
 * Record for representing the response to an external identity link request.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-29
 * @contact: https://www.linkedin.com/in/elmansyah
 */
public record ExternalIdentityLinkResponse(
        UUID id,
        String providerId,
        String issuerUri,
        UUID userId,
        UUID tenantId,
        Instant linkedAt,
        Instant revokedAt) {}
