package com.elsyah.tech.javara.middleware.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * ApplicationBrandingProperties holds the branding configuration for the application.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-30
 * @contact: https://www.linkedin.com/in/elmansyah
 */
@ConfigurationProperties(prefix = "app.branding")
public record ApplicationBrandingProperties(
        @DefaultValue("JAVARA") String poweredBy) {
    public ApplicationBrandingProperties {
        poweredBy = poweredBy == null ? "" : poweredBy.strip();
        if (poweredBy.length() > 80
                || poweredBy.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException(
                    "app.branding.powered-by must contain at most 80 printable characters");
        }
    }
}
