package com.elsyah.tech.javara.request.auth;

import java.util.Set;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

/**
 * Record for representing the request to create a new service client.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2024-06-15
 * @contact: https://www.linkedin.com/in/elmansyah
 */
public record CreateServiceClientRequest(
        @NotBlank @Size(max = 100) String name,
        @NotEmpty Set<@NotBlank @Size(max = 100) String> scopes) {
}
