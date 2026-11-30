package com.elsyah.tech.javara.request.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Record for representing the request to get MFA passkey enrollment options.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2024-06-15
 * @contact: https://www.linkedin.com/in/elmansyah
 */
public record MfaPasskeyEnrollmentOptionsRequest(
        @NotBlank @Size(max = 1024) String currentPassword) {}
