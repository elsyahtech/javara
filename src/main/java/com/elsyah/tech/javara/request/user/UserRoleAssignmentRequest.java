package com.elsyah.tech.javara.request.user;

import java.util.List;
import java.util.ArrayList;
import java.util.Collections;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Record for representing the request to assign roles to a user.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2024-06-15
 * @contact: https://www.linkedin.com/in/elmansyah
 */
public record UserRoleAssignmentRequest(
        @NotEmpty
        @Size(max = 50)
        List<@Pattern(regexp = "^[A-Z][A-Z0-9_]{1,63}$") String> roles) {
    public UserRoleAssignmentRequest {
        roles = roles == null
                ? List.of()
                : Collections.unmodifiableList(new ArrayList<>(roles));
    }
}
