package com.elsyah.tech.javara.middleware.tenancy;

import java.util.Optional;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import com.elsyah.tech.javara.exception.ApiException;

/**
 * TenantScopeService is a service for managing tenant scope.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-30
 * @contact: https://www.linkedin.com/in/elmansyah
 */
@Service
public class TenantScopeService {
    private final JdbcTemplate jdbcTemplate;
    private final TenancyProperties properties;

    public TenantScopeService(JdbcTemplate jdbcTemplate, TenancyProperties properties) {
        this.jdbcTemplate = jdbcTemplate;
        this.properties = properties;
    }

    public Optional<UUID> currentTenantId() {
        Optional<TenantContextHolder.TenantContext> current = TenantContextHolder.current();
        if (current.isPresent()) {
            return Optional.ofNullable(current.get().tenantId());
        }
        if (properties.mode() == TenancyMode.SINGLE) {
            return Optional.of(defaultTenantId());
        }
        return Optional.empty();
    }

    public UUID requireTenantId() {
        return currentTenantId().orElseThrow(() -> new ApiException(
                "The X-Tenant-Key header is required for this request",
                HttpStatus.BAD_REQUEST));
    }

    public TenantIdentityModel identityModel() {
        return identityModel(requireTenantId());
    }

    public TenantIdentityModel identityModel(UUID tenantId) {
        String identityModel = jdbcTemplate.queryForObject(
                "SELECT identity_model FROM javara_tenants WHERE id = ? AND status = 'ACTIVE'",
                String.class,
                tenantId);
        if (identityModel == null) {
            throw new IllegalStateException("The selected tenant identity model is unavailable");
        }
        return TenantIdentityModel.valueOf(identityModel);
    }

    public UUID identityTenantId() {
        return identityTenantId(requireTenantId());
    }

    public UUID identityTenantId(UUID tenantId) {
        return identityModel(tenantId) == TenantIdentityModel.TENANT_LOCAL ? tenantId : null;
    }

    public TenantRegistrationPolicy registrationPolicy() {
        String registrationPolicy = jdbcTemplate.queryForObject(
                "SELECT registration_policy FROM javara_tenants "
                        + "WHERE id = ? AND status = 'ACTIVE'",
                String.class,
                requireTenantId());
        if (registrationPolicy == null) {
            throw new IllegalStateException("The selected tenant registration policy is unavailable");
        }
        return TenantRegistrationPolicy.valueOf(registrationPolicy);
    }

    public boolean isSharedMode() {
        return properties.mode() == TenancyMode.SHARED;
    }

    private UUID defaultTenantId() {
        UUID tenantId = jdbcTemplate.queryForObject(
                """
                SELECT id
                FROM javara_tenants
                WHERE tenant_key = 'default' AND status = 'ACTIVE'
                """,
                UUID.class);
        if (tenantId == null) {
            throw new IllegalStateException("The default organization is unavailable");
        }
        return tenantId;
    }
}
