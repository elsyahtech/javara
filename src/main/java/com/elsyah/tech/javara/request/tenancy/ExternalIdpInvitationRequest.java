package com.elsyah.tech.javara.request.tenancy;

import java.util.UUID;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Record for representing the request to invite an external IDP user.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2024-06-15
 * @contact: https://www.linkedin.com/in/elmansyah
 */
public record ExternalIdpInvitationRequest(
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Size(max = 1024) String issuerUri,
        @NotBlank @Pattern(regexp = "[A-Z][A-Z0-9_]{1,63}") String roleKey,
        UUID targetUserId) {}
