package com.elsyah.tech.javara.middleware.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * ApplicationIdentityConfiguration is a configuration class that enables identity properties for the application.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-30
 * @contact: https://www.linkedin.com/in/elmansyah
 */
@Configuration
@EnableConfigurationProperties({
    ApplicationIdentityProperties.class,
    ApplicationBrandingProperties.class
})
public class ApplicationIdentityConfiguration {}
