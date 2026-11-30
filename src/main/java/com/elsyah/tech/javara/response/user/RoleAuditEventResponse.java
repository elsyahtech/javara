package com.elsyah.tech.javara.response.user;

import java.time.Instant;
import java.util.UUID;

import tools.jackson.databind.JsonNode;

/**
 * Record for representing the response to a role audit event request.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-29
 * @contact: https://www.linkedin.com/in/elmansyah
 */
public record RoleAuditEventResponse(
        UUID id,
        String eventType,
        String actorType,
        UUID actorUserId,
        UUID targetUserId,
        String roleKey,
        JsonNode beforeState,
        JsonNode afterState,
        Instant occurredAt) {}
