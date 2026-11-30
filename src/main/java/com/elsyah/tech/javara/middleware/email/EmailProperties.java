package com.elsyah.tech.javara.middleware.email;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * EmailProperties holds the email configuration for the application.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-30
 * @contact: https://www.linkedin.com/in/elmansyah
 */
@ConfigurationProperties(prefix = "app.email")
public record EmailProperties(
        @DefaultValue("true") boolean enabled,
        @DefaultValue("24h") Duration verificationTokenTtl,
        @DefaultValue("") String fromAddress,
        @DefaultValue("http://localhost:8080") String publicBaseUrl) {}
