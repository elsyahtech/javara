package com.elsyah.tech.javara.request.tenancy;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Record for representing the request to accept an external IDP invitation.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2024-06-15
 * @contact: https://www.linkedin.com/in/elmansyah
 */
public record AcceptExternalIdpInvitationRequest(
        @NotBlank @Size(max = 128) String token) {}
