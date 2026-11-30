package com.elsyah.tech.javara.response.user;

import java.util.List;

/**
 * Record for representing the response to a role request.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-29
 * @contact: https://www.linkedin.com/in/elmansyah
 */
public record RoleResponse(
        String key,
        String displayName,
        String description,
        boolean systemManaged,
        List<String> permissions) {}
