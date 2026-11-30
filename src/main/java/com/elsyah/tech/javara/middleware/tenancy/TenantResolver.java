package com.elsyah.tech.javara.middleware.tenancy;

import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * TenantResolver is a service for resolving tenant information.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-30
 * @contact: https://www.linkedin.com/in/elmansyah
 */
@Service
public class TenantResolver {
    private final JdbcTemplate jdbcTemplate;

    public TenantResolver(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public TenantContextHolder.TenantContext resolveActiveTenant(String tenantKey) {
        List<TenantContextHolder.TenantContext> tenants = jdbcTemplate.query(
                """
                SELECT id, tenant_key
                FROM javara_tenants
                WHERE tenant_key = ? AND status = 'ACTIVE'
                """,
                (result, rowNumber) -> new TenantContextHolder.TenantContext(
                        result.getObject("id", UUID.class),
                        result.getString("tenant_key")),
                tenantKey);
        return tenants.isEmpty() ? null : tenants.getFirst();
    }
}
