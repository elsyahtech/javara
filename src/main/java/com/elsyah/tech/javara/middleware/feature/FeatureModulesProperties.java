package com.elsyah.tech.javara.middleware.feature;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * FeatureModulesProperties holds the feature module configuration for the application.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-30
 * @contact: https://www.linkedin.com/in/elmansyah
 */
@ConfigurationProperties(prefix = "app.features")
public record FeatureModulesProperties(
        Boolean authApi,
        Boolean resourceServer,
        Boolean rateLimiting,
        Boolean identityManagement) {
    public FeatureModulesProperties {
        authApi = authApi == null ? true : authApi;
        resourceServer = resourceServer == null ? true : resourceServer;
        rateLimiting = rateLimiting == null ? true : rateLimiting;
        identityManagement = identityManagement != null && identityManagement;
    }
}
