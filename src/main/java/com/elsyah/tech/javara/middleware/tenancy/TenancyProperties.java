package com.elsyah.tech.javara.middleware.tenancy;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * TenancyProperties is a record for holding tenancy configuration properties.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-30
 * @contact: https://www.linkedin.com/in/elmansyah
 */
@ConfigurationProperties(prefix = "app.tenancy")
public record TenancyProperties(TenancyMode mode) {
    public TenancyProperties {
        mode = mode == null ? TenancyMode.SINGLE : mode;
    }
}
