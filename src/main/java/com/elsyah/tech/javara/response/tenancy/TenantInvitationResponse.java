package com.elsyah.tech.javara.response.tenancy;

import java.time.Instant;
import java.util.UUID;

public record TenantInvitationResponse(
        UUID id,
        String email,
        String roleKey,
        Instant expiresAt) {}
