package com.elsyah.tech.javara.request.auth;

import com.elsyah.tech.javara.entity.auth.MfaMethod;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * LoginRequest is used to represent the request for user login.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2024-06-15
 * @contact: https://www.linkedin.com/in/elmansyah
 */
public record LoginRequest(
        @NotBlank(message = "email is required")
        @Email(message = "email is not valid")
        @Size(max = 255)
        String email,

        @NotBlank(message = "password is required")
        @Size(max = 1024, message = "password must be at most 1024 characters")
        String password,

        MfaMethod mfaMethod
) {
    public LoginRequest(String email, String password) {
        this(email, password, null);
    }
}
