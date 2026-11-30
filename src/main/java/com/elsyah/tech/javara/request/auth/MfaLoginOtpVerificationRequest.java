package com.elsyah.tech.javara.request.auth;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * Record for representing the request to verify MFA login via OTP.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2024-06-15
 * @contact: https://www.linkedin.com/in/elmansyah
 */
public record MfaLoginOtpVerificationRequest(
        @NotNull UUID challengeId,
        @NotBlank @Pattern(regexp = "[0-9]{8}") String code) {}
