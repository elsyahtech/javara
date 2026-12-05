package com.elsyah.tech.javara.config;

import java.time.DateTimeException;
import java.time.ZoneId;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * TimeProperties is a configuration properties class that holds the time zone configuration for the application.
 * 
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-30
 * @contact: https://www.linkedin.com/in/elmansyah
 */
@ConfigurationProperties(prefix = "app")
public record TimeProperties(@DefaultValue("UTC") String timeZone) {
    public TimeProperties {
        if (timeZone == null || timeZone.isBlank()) {
            throw new IllegalArgumentException("app.time-zone must not be blank");
        }
        try {
            ZoneId.of(timeZone);
        } catch (DateTimeException exception) {
            throw new IllegalArgumentException(
                    "app.time-zone must be a valid Java time zone: " + timeZone,
                    exception);
        }
    }

    public ZoneId zoneId() {
        return ZoneId.of(timeZone);
    }
}
