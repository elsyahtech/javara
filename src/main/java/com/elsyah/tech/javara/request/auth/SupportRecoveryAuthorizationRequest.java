package com.elsyah.tech.javara.request.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Record for representing the request to authorize support recovery.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2024-06-15
 * @contact: https://www.linkedin.com/in/elmansyah
 */
public record SupportRecoveryAuthorizationRequest(
        @NotBlank(message = "currentPassword is required")
        @Size(max = 72, message = "currentPassword must be at most 72 characters")
        String currentPassword,
        @NotBlank(message = "supportCaseReference is required")
        @Size(max = 100, message = "supportCaseReference must be at most 100 characters")
        String supportCaseReference) {}
