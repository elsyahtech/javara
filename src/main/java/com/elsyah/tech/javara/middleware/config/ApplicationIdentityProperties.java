package com.elsyah.tech.javara.middleware.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * ApplicationIdentityProperties holds the identity configuration for the application.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-30
 * @contact: https://www.linkedin.com/in/elmansyah
 */
@ConfigurationProperties(prefix = "app")
public record ApplicationIdentityProperties(
        @DefaultValue("JAVARA") String name) {
    public ApplicationIdentityProperties {
        name = name == null ? "" : name.strip();
        if (name.isBlank() || name.length() > 80 || containsControlCharacter(name)) {
            throw new IllegalArgumentException(
                    "app.name must contain 1 to 80 printable characters");
        }
    }

    private static boolean containsControlCharacter(String value) {
        return value.chars().anyMatch(Character::isISOControl);
    }
}
