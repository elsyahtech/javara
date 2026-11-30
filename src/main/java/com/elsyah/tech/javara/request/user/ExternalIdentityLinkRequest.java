package com.elsyah.tech.javara.request.user;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Record for representing the request to link an external identity.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2024-06-15
 * @contact: https://www.linkedin.com/in/elmansyah
 */
public record ExternalIdentityLinkRequest(
        @NotNull UUID userId,
        @NotBlank @Size(max = 1024) String issuerUri,
        @NotBlank @Size(max = 512) String subject) {}
