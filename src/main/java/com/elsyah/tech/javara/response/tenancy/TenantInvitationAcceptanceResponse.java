package com.elsyah.tech.javara.response.tenancy;

import java.util.UUID;

public record TenantInvitationAcceptanceResponse(
        UUID userId,
        String email,
        UUID tenantId,
        String tenantKey) {}
