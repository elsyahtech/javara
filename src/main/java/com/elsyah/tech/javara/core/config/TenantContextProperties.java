package com.elsyah.tech.javara.core.config;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("app.security.tenant-context")
public record TenantContextProperties(List<String> tenantScopedPaths) {
	public TenantContextProperties {
		tenantScopedPaths = tenantScopedPaths == null ? List.of() : List.copyOf(tenantScopedPaths);
	}
}
