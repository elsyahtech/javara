package com.elsyah.tech.javara.service.user;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.elsyah.tech.javara.entity.user.AuthenticationSource;
import com.elsyah.tech.javara.entity.user.UserEntity;
import com.elsyah.tech.javara.middleware.security.ExternalIdpProperties;
import com.elsyah.tech.javara.middleware.security.ExternalIdpProperties.BootstrapAdmin;
import com.elsyah.tech.javara.middleware.security.ExternalIdpProperties.Provider;
import com.elsyah.tech.javara.middleware.tenancy.TenantScopeService;
import com.elsyah.tech.javara.middleware.tenancy.TenantIdentityModel;
import com.elsyah.tech.javara.repository.user.UserRepository;

/**
 * Service for bootstrapping users through external identity providers.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-29
 * @contact: https://www.linkedin.com/in/elmansyah
 */
@Service
@ConditionalOnProperty(
        prefix = "app.security.external-idp",
        name = "enabled",
        havingValue = "true")
public class ExternalIdentityBootstrapService {
    private final JdbcTemplate jdbcTemplate;
    private final UserRepository userRepository;
    private final UserRoleService userRoleService;
    private final RoleAuditService roleAuditService;
    private final TenantScopeService tenantScopeService;
    private final ExternalIdpProperties properties;

    public ExternalIdentityBootstrapService(
            JdbcTemplate jdbcTemplate,
            UserRepository userRepository,
            UserRoleService userRoleService,
            RoleAuditService roleAuditService,
            TenantScopeService tenantScopeService,
            ExternalIdpProperties properties) {
        this.jdbcTemplate = jdbcTemplate;
        this.userRepository = userRepository;
        this.userRoleService = userRoleService;
        this.roleAuditService = roleAuditService;
        this.tenantScopeService = tenantScopeService;
        this.properties = properties;
    }

    @Transactional
    public void createInitialAdministrator(BootstrapAdmin bootstrap) {
        if (!bootstrap.enabled()) {
            return;
        }
        Provider provider = properties.providerOrNull(bootstrap.issuerUri());
        if (provider == null) {
            throw new IllegalStateException(
                    "External bootstrap issuer is not in the trusted provider list");
        }

        UUID tenantId = jdbcTemplate.query(
                """
                SELECT id
                FROM javara_tenants
                WHERE tenant_key = ? AND status = 'ACTIVE'
                """,
                result -> result.next() ? result.getObject("id", UUID.class) : null,
                bootstrap.tenantKey());
        if (tenantId == null) {
            throw new IllegalStateException(
                    "External bootstrap tenant was not found. Run tenant setup first or "
                            + "configure an existing active tenant key.");
        }

        String identityModel = jdbcTemplate.queryForObject(
                "SELECT identity_model FROM javara_tenants WHERE id = ?",
                String.class,
                tenantId);
        UUID identityTenantId = TenantIdentityModel.TENANT_LOCAL.name().equals(identityModel)
                ? tenantId
                : null;
        String bootstrapKey = bootstrapKey(provider.issuerUri(), bootstrap.subject());
        Boolean alreadyCompleted = jdbcTemplate.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM javara_external_identity_bootstrap WHERE bootstrap_key = ?)",
                Boolean.class,
                bootstrapKey);
        if (Boolean.TRUE.equals(alreadyCompleted)) {
            return;
        }
        if (userRepository.existsByEmailInIdentityScope(bootstrap.email(), identityTenantId)) {
            throw new IllegalStateException(
                    "External bootstrap email already belongs to an account. Bootstrap will "
                            + "not link identities by email; provision or link it explicitly.");
        }

        UserEntity admin = new UserEntity();
        admin.setId(UUID.randomUUID());
        admin.setEmail(bootstrap.email().strip());
        admin.setIdentityTenantId(identityTenantId);
        admin.setAuthenticationSource(AuthenticationSource.EXTERNAL);
        admin.setPassword(null);
        admin.setIsActive(true);
        admin.setEmailVerified(false);
        UserEntity createdAdmin = userRepository.saveAndFlush(admin);

        try {
            jdbcTemplate.update(
                    """
                    INSERT INTO javara_external_identities
                        (issuer_uri, subject, tenant_id, user_id, linked_by)
                    VALUES (?, ?, ?, ?, NULL)
                    """,
                    provider.issuerUri(),
                    bootstrap.subject(),
                    identityTenantId,
                    createdAdmin.getId());
        } catch (DuplicateKeyException exception) {
            throw new IllegalStateException(
                    "External bootstrap identity is already linked to another account",
                    exception);
        }

        userRoleService.assignInitialRoles(
                createdAdmin.getId(),
                tenantId,
                List.of(tenantScopeService.isSharedMode() ? "TENANT_ADMIN" : "ADMIN"));
        if (bootstrap.platformAdministrator()) {
            jdbcTemplate.update(
                    """
                    INSERT INTO javara_platform_administrators (user_id)
                    VALUES (?)
                    ON CONFLICT (user_id) DO NOTHING
                    """,
                    createdAdmin.getId());
        }
        roleAuditService.record(
                RoleAuditService.EventType.EXTERNAL_IDENTITY_LINKED,
                tenantId,
                null,
                createdAdmin.getId(),
                null,
                null,
                Map.of(
                        "provider", provider.id(),
                        "subjectHash", HexFormat.of().formatHex(sha256(bootstrap.subject()))));
        jdbcTemplate.update(
                """
                INSERT INTO javara_external_identity_bootstrap (bootstrap_key)
                VALUES (?)
                """,
                bootstrapKey);
    }

    private static String bootstrapKey(String issuer, String subject) {
        return HexFormat.of().formatHex(sha256(issuer + "\u0000" + subject));
    }

    private static byte[] sha256(String value) {
        try {
            return MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }
}
