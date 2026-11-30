package com.elsyah.tech.javara.middleware.feature;

import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.beans.factory.BeanDefinitionStoreException;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

/**
 * FeatureModulesConfiguration is a configuration class for setting up feature modules in the application.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-30
 * @contact: https://www.linkedin.com/in/elmansyah
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(FeatureModulesProperties.class)
public class FeatureModulesConfiguration {
    @Bean
    static BeanFactoryPostProcessor featureDependencyValidator(Environment environment) {
        return beanFactory -> {
            boolean authApi = environment.getProperty(
                    "app.features.auth-api", Boolean.class, true);
            boolean resourceServer = environment.getProperty(
                    "app.features.resource-server", Boolean.class, true);
            boolean serviceAuth = environment.getProperty(
                    "app.security.service-auth.enabled", Boolean.class, true);
            boolean identityManagement = environment.getProperty(
                    "app.features.identity-management", Boolean.class, false);
            boolean externalIdp = environment.getProperty(
                    "app.security.external-idp.enabled", Boolean.class, false);

            if (authApi && !resourceServer) {
                throw new BeanDefinitionStoreException(
                        "Feature 'auth-api' requires 'resource-server'. Enable "
                                + "app.features.resource-server or disable app.features.auth-api.");
            }
            if (serviceAuth && !resourceServer) {
                throw new BeanDefinitionStoreException(
                        "Feature 'service-auth' requires 'resource-server'. Enable "
                                + "app.features.resource-server or disable "
                                + "app.security.service-auth.enabled.");
            }
            if (identityManagement && !resourceServer) {
                throw new BeanDefinitionStoreException(
                        "Feature 'identity-management' requires 'resource-server'. Enable "
                                + "app.features.resource-server or disable "
                                + "app.features.identity-management.");
            }
            if (externalIdp && !resourceServer) {
                throw new BeanDefinitionStoreException(
                        "External IdP authentication requires 'resource-server'.");
            }
            if (externalIdp && authApi) {
                throw new BeanDefinitionStoreException(
                        "External IdP and built-in auth-api token issuance are mutually exclusive. "
                                + "Disable app.features.auth-api when external IdP is enabled.");
            }
            if (externalIdp && serviceAuth) {
                throw new BeanDefinitionStoreException(
                        "External IdP mode does not issue JAVARA service tokens. Disable "
                                + "app.security.service-auth.enabled.");
            }
            if (externalIdp && !identityManagement) {
                throw new BeanDefinitionStoreException(
                        "External IdP mode requires app.features.identity-management=true "
                                + "for controlled identity linking and authorization.");
            }
        };
    }
}
