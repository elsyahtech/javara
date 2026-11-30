package com.elsyah.tech.javara.middleware.tenancy;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import tools.jackson.databind.ObjectMapper;

/**
 * TenantWebConfiguration is a configuration class for setting up tenant-related web filters.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-30
 * @contact: https://www.linkedin.com/in/elmansyah
 */
@Configuration(proxyBeanMethods = false)
public class TenantWebConfiguration {
    @Bean
    public TenantContextFilter tenantContextFilter(
            TenantResolver tenantResolver,
            TenancyProperties properties,
            ObjectMapper objectMapper) {
        return new TenantContextFilter(tenantResolver, properties, objectMapper);
    }

    @Bean
    public FilterRegistrationBean<TenantContextFilter> tenantContextFilterRegistration(
            TenantContextFilter filter) {
        FilterRegistrationBean<TenantContextFilter> registration =
                new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }
}
