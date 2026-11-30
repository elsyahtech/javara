package com.elsyah.tech.javara.middleware.security;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * SuspiciousAuthenticationConfiguration is a configuration class for setting up suspicious authentication functionality.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-30
 * @contact: https://www.linkedin.com/in/elmansyah
 */
@Configuration
@ConditionalOnProperty(
        prefix = "app.features",
        name = "auth-api",
        havingValue = "true",
        matchIfMissing = true)
@EnableConfigurationProperties(SuspiciousAuthenticationProperties.class)
public class SuspiciousAuthenticationConfiguration {
}
