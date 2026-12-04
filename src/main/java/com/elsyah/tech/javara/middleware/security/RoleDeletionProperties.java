package com.elsyah.tech.javara.middleware.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.security.roles")
public record RoleDeletionProperties(DeletionMode deletionMode) {
    public RoleDeletionProperties {
        deletionMode = deletionMode == null ? DeletionMode.SOFT : deletionMode;
    }

    public enum DeletionMode {
        SOFT,
        HARD
    }
}
