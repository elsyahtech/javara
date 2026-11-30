package com.elsyah.tech.javara.service.user;

import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.elsyah.tech.javara.entity.user.UserEntity;
import com.elsyah.tech.javara.middleware.config.ApplicationIdentityProperties;
import com.elsyah.tech.javara.middleware.tenancy.TenantScopeService;
import com.elsyah.tech.javara.repository.user.UserRepository;
import com.elsyah.tech.javara.utils.security.PasswordHashService;

/**
 * Service for bootstrapping the initial administrator user.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-29
 * @contact: https://www.linkedin.com/in/elmansyah
 */
@Service
@ConditionalOnProperty(
        prefix = "app.features",
        name = "auth-api",
        havingValue = "true",
        matchIfMissing = true)
public class BootstrapAdminService {
    private final JdbcTemplate jdbcTemplate;
    private final UserRepository userRepository;
    private final PasswordHashService passwordHashService;
    private final PasswordPolicyService passwordPolicyService;
    private final UserRoleService userRoleService;
    private final ApplicationIdentityProperties applicationIdentity;
    private final TenantScopeService tenantScopeService;

    public BootstrapAdminService(
            JdbcTemplate jdbcTemplate,
            UserRepository userRepository,
            PasswordHashService passwordHashService,
            PasswordPolicyService passwordPolicyService,
            UserRoleService userRoleService,
            ApplicationIdentityProperties applicationIdentity,
            TenantScopeService tenantScopeService) {
        this.jdbcTemplate = jdbcTemplate;
        this.userRepository = userRepository;
        this.passwordHashService = passwordHashService;
        this.passwordPolicyService = passwordPolicyService;
        this.userRoleService = userRoleService;
        this.applicationIdentity = applicationIdentity;
        this.tenantScopeService = tenantScopeService;
    }

    @Transactional
    public void createInitialAdmin(String email, String password) {
        var existingUser = userRepository.findGlobalByEmail(email);
        if (existingUser.isPresent()) {
            if (tenantScopeService.isSharedMode()) {
                Boolean platformAdministrator = jdbcTemplate.queryForObject(
                        """
                        SELECT EXISTS (
                            SELECT 1 FROM javara_platform_administrators WHERE user_id = ?
                        )
                        """,
                        Boolean.class,
                        existingUser.get().getId());
                if (!Boolean.TRUE.equals(platformAdministrator)) {
                    throw new IllegalStateException(
                            "Bootstrap admin email already belongs to a non-platform account");
                }
                return;
            }
            if (!userRepository.hasPermission(
                    existingUser.get().getId(),
                    "users:manage",
                    tenantScopeService.requireTenantId())) {
                throw new IllegalStateException(
                        "Bootstrap admin email already belongs to a non-admin account");
            }
            addPlatformAdministrator(existingUser.get().getId());
            return;
        }
        if (!passwordPolicyService.isPasswordAllowed(password)) {
            throw new IllegalStateException(
                    "Bootstrap administrator password was rejected by the password policy. "
                            + "Configure a unique password before starting "
                            + applicationIdentity.name() + ".");
        }

        UserEntity admin = new UserEntity();
        admin.setId(UUID.randomUUID());
        admin.setEmail(email);
        admin.setPassword(passwordHashService.encode(password));
        admin.setIsActive(true);
        UserEntity createdAdmin = userRepository.saveAndFlush(admin);
        if (!tenantScopeService.isSharedMode()) {
            userRoleService.assignInitialRoles(
                    createdAdmin.getId(),
                    tenantScopeService.requireTenantId(),
                    java.util.List.of("ADMIN"));
        }
        addPlatformAdministrator(createdAdmin.getId());
    }

    private void addPlatformAdministrator(UUID userId) {
        jdbcTemplate.update(
                """
                INSERT INTO javara_platform_administrators (user_id)
                VALUES (?)
                ON CONFLICT (user_id) DO NOTHING
                """,
                userId);
    }
}
