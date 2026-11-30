package com.elsyah.tech.javara.middleware.security;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * SecurityHeadersProperties is a record for holding security header configuration properties.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-30
 * @contact: https://www.linkedin.com/in/elmansyah
 */
@ConfigurationProperties(prefix = "app.security.headers")
public record SecurityHeadersProperties(@DefaultValue("true") boolean enabled) {}
