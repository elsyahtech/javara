package com.elsyah.tech.javara.request.tenancy;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ExternalIdpRecoveryInvitationRequest(
        @NotNull UUID userId,
        @NotBlank @Size(max = 1024) String issuerUri) {}
