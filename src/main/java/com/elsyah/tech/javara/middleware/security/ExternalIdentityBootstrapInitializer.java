package com.elsyah.tech.javara.middleware.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import com.elsyah.tech.javara.service.user.ExternalIdentityBootstrapService;

/**
 * ExternalIdentityBootstrapInitializer is a component that initializes the external identity bootstrap.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-30
 * @contact: https://www.linkedin.com/in/elmansyah
 */
@Component
@ConditionalOnProperty(
        prefix = "app.security.external-idp",
        name = "enabled",
        havingValue = "true")
public class ExternalIdentityBootstrapInitializer implements SmartInitializingSingleton {
    private static final Logger logger =
            LoggerFactory.getLogger(ExternalIdentityBootstrapInitializer.class);

    private final ExternalIdpProperties properties;
    private final ExternalIdentityBootstrapService bootstrapService;

    public ExternalIdentityBootstrapInitializer(
            ExternalIdpProperties properties,
            ExternalIdentityBootstrapService bootstrapService) {
        this.properties = properties;
        this.bootstrapService = bootstrapService;
    }

    @Override
    public void afterSingletonsInstantiated() {
        ExternalIdpProperties.BootstrapAdmin bootstrap = properties.bootstrapAdmin();
        if (bootstrap.enabled()) {
            bootstrapService.createInitialAdministrator(bootstrap);
            logger.warn(
                    "External IdP bootstrap administrator was provisioned from explicit "
                            + "issuer and subject configuration. Disable bootstrap after "
                            + "the initial identity is verified.");
        }
    }
}
