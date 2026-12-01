package com.elsyah.tech.javara.response.tenancy;

import java.time.Instant;
import java.util.UUID;

public record ExternalIdpRecoveryInvitationResponse(
        UUID id,
        String email,
        Instant expiresAt) {}
