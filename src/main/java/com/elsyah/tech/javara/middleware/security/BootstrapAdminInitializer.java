package com.elsyah.tech.javara.middleware.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import com.elsyah.tech.javara.service.user.BootstrapAdminService;

/**
 * BootstrapAdminInitializer is a component that initializes the bootstrap admin user.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-30
 * @contact: https://www.linkedin.com/in/elmansyah
 */
@Component
@ConditionalOnProperty(
        prefix = "app.security.bootstrap-admin",
        name = "enabled",
        havingValue = "true")
@ConditionalOnProperty(
        prefix = "app.features",
        name = "auth-api",
        havingValue = "true",
        matchIfMissing = true)
public class BootstrapAdminInitializer implements SmartInitializingSingleton {
    private static final Logger logger = LoggerFactory.getLogger(BootstrapAdminInitializer.class);

    private final BootstrapAdminProperties properties;
    private final BootstrapAdminService bootstrapAdminService;

    public BootstrapAdminInitializer(
            BootstrapAdminProperties properties,
            BootstrapAdminService bootstrapAdminService) {
        this.properties = properties;
        this.bootstrapAdminService = bootstrapAdminService;
    }

    @Override
    public void afterSingletonsInstantiated() {
        bootstrapAdminService.createInitialAdmin(properties.email(), properties.password());
        logger.warn(
                "Initial administrator bootstrap completed; remove the bootstrap password from config/application.yml and disable app.security.bootstrap-admin.enabled");
    }
}
