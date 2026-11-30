package com.elsyah.tech.javara.request.user;

import java.util.List;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Record for representing the request to provision an external identity.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2024-06-15
 * @contact: https://www.linkedin.com/in/elmansyah
 */
public record ExternalIdentityProvisionRequest(
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Size(max = 1024) String issuerUri,
        @NotBlank @Size(max = 512) String subject,
        @Size(max = 32)
                List<@NotBlank @Pattern(regexp = "[A-Z][A-Z0-9_]{1,63}") String> roleKeys) {}
