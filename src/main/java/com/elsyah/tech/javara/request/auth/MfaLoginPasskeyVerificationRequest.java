package com.elsyah.tech.javara.request.auth;

import java.util.UUID;

import tools.jackson.databind.JsonNode;

import jakarta.validation.constraints.NotNull;

/**
 * Record for representing the request to verify MFA login via passkey.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2024-06-15
 * @contact: https://www.linkedin.com/in/elmansyah
 */
public record MfaLoginPasskeyVerificationRequest(
        @NotNull UUID challengeId,
        @NotNull JsonNode credential) {}
