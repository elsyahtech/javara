package com.elsyah.tech.javara.middleware.tenancy;

import org.springframework.beans.factory.BeanDefinitionStoreException;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * TenancyConfiguration is a configuration class for setting up tenancy.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-30
 * @contact: https://www.linkedin.com/in/elmansyah
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(TenancyProperties.class)
public class TenancyConfiguration {
    @Bean
    static BeanFactoryPostProcessor tenancyModeValidator(Environment environment) {
        return beanFactory -> {
            String configuredMode = environment.getProperty("app.tenancy.mode", "SINGLE");
            boolean tenantSetupCommand =
                    environment.getProperty("app.commands.tenant-setup", Boolean.class, false);
            if (!"SINGLE".equalsIgnoreCase(configuredMode)
                    && !"SHARED".equalsIgnoreCase(configuredMode)) {
                throw new BeanDefinitionStoreException(
                        "Invalid app.tenancy.mode '" + configuredMode
                                + "'. Supported values are SINGLE and SHARED.");
            }
            if ("SHARED".equalsIgnoreCase(configuredMode) && !tenantSetupCommand) {
                boolean authApiEnabled =
                        environment.getProperty("app.features.auth-api", Boolean.class, true);
                boolean resourceServerEnabled =
                        environment.getProperty("app.features.resource-server", Boolean.class, true);
                boolean identityManagementEnabled = environment.getProperty(
                        "app.features.identity-management", Boolean.class, false);
                boolean serviceAuthEnabled =
                        environment.getProperty("app.security.service-auth.enabled", Boolean.class, true);
                if (!resourceServerEnabled
                        || (!authApiEnabled && !identityManagementEnabled)) {
                    throw new BeanDefinitionStoreException(
                            "Tenancy mode 'SHARED' requires resource-server and either auth-api "
                                    + "or identity-management to be enabled.");
                }
                if (serviceAuthEnabled) {
                    throw new BeanDefinitionStoreException(
                            "Tenancy mode 'SHARED' requires app.security.service-auth.enabled=false; "
                                    + "service-client credentials are not tenant-scoped.");
                }
            }
        };
    }

    @Bean
    @Order(Ordered.HIGHEST_PRECEDENCE)
    public ApplicationRunner tenancyModeStartupCheck(
            JdbcTemplate jdbcTemplate, TenancyProperties properties) {
        return arguments -> {
            jdbcTemplate.update(
                    """
                    INSERT INTO javara_installation_settings (setting_id, tenancy_mode)
                    VALUES (1, ?)
                    ON CONFLICT (setting_id) DO NOTHING
                    """,
                    properties.mode().name());
            String persistedMode = jdbcTemplate.queryForObject(
                    "SELECT tenancy_mode FROM javara_installation_settings WHERE setting_id = 1",
                    String.class);
            if (!properties.mode().name().equals(persistedMode)) {
                throw new IllegalStateException(
                        "Configured tenancy mode '" + properties.mode()
                                + "' does not match the database's recorded mode '"
                                + persistedMode
                                + "'. Changing tenancy mode requires an explicit data migration; "
                                + "restore the original setting or migrate the database first.");
            }
        };
    }
}
