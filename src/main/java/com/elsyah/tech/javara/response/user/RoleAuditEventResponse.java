package com.elsyah.tech.javara.response.user;

import java.time.Instant;
import java.util.UUID;

import tools.jackson.databind.JsonNode;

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
