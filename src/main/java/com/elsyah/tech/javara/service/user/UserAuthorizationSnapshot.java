package com.elsyah.tech.javara.service.user;

import java.util.List;

/**
 * Snapshot of user authorization details, including roles and authorities.
 *
 * @param roles       List of roles assigned to the user.
 * @param authorities List of authorities granted to the user.
 *
 * author: Elmansyah
 * @version: 1.0.0
 * @since: 2024-06-15
 * @contact: https://www.linkedin.com/in/elmansyah
 */
public record UserAuthorizationSnapshot(List<String> roles, List<String> authorities) {
    public UserAuthorizationSnapshot {
        roles = List.copyOf(roles);
        authorities = List.copyOf(authorities);
    }
}
