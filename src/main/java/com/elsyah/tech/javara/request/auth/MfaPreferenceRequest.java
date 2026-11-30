package com.elsyah.tech.javara.request.auth;

import com.elsyah.tech.javara.entity.auth.MfaMethod;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Record for representing the request to set MFA preferences.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2024-06-15
 * @contact: https://www.linkedin.com/in/elmansyah
 */
public record MfaPreferenceRequest(
        @NotNull MfaMethod method,
        @NotBlank @Size(max = 1024) String currentPassword) {}
