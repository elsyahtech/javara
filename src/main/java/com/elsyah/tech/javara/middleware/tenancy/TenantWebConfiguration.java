package com.elsyah.tech.javara.middleware.tenancy;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import tools.jackson.databind.ObjectMapper;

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
