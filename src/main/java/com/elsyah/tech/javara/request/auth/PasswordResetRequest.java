package com.elsyah.tech.javara.request.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Record for representing the request to reset the password.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2024-06-15
 * @contact: https://www.linkedin.com/in/elmansyah
 */
public record PasswordResetRequest(
        @NotBlank(message = "email is required")
        @Email(message = "email must be valid")
        @Size(max = 255, message = "email must be at most 255 characters")
        String email) {}
