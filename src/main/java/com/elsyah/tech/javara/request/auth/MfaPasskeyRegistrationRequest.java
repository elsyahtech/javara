package com.elsyah.tech.javara.request.auth;

import java.util.UUID;

import tools.jackson.databind.JsonNode;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Record for representing the request to register a MFA passkey.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2024-06-15
 * @contact: https://www.linkedin.com/in/elmansyah
 */
public record MfaPasskeyRegistrationRequest(
        @NotNull UUID challengeId,
        @NotBlank @Size(max = 100) String label,
        @NotNull JsonNode credential) {}
