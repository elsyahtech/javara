package com.elsyah.tech.javara.unit.user.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentCaptor.forClass;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.JdbcTemplate;

import com.elsyah.tech.javara.entity.user.UserEntity;
import com.elsyah.tech.javara.entity.user.UserRole;
import com.elsyah.tech.javara.middleware.config.ApplicationIdentityProperties;
import com.elsyah.tech.javara.middleware.tenancy.TenantScopeService;
import com.elsyah.tech.javara.repository.user.UserRepository;
import com.elsyah.tech.javara.service.user.BootstrapAdminService;
import com.elsyah.tech.javara.service.user.PasswordPolicyService;
import com.elsyah.tech.javara.service.user.UserRoleService;
import com.elsyah.tech.javara.utils.security.PasswordHashService;

class BootstrapAdminServiceTests {
    private static final UUID TENANT_ID = UUID.randomUUID();

    private static TenantScopeService tenantScopeService() {
        TenantScopeService tenantScopeService = mock(TenantScopeService.class);
        when(tenantScopeService.requireTenantId()).thenReturn(TENANT_ID);
        return tenantScopeService;
    }

    private static PasswordPolicyService allowedPasswordPolicy() {
        PasswordPolicyService policy = mock(PasswordPolicyService.class);
        when(policy.isPasswordAllowed(org.mockito.ArgumentMatchers.anyString())).thenReturn(true);
        return policy;
    }

    // Verifies that bootstrap creates a hashed-password ADMIN when the email is unused.
    @Test
    void createsInitialAdminWhenEmailIsUnused() {
        UserRepository repository = mock(UserRepository.class);
        UserRoleService roleService = mock(UserRoleService.class);
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        PasswordHashService passwordHashService = new PasswordHashService("ARGON2");
        when(repository.findGlobalByEmail("admin@example.com")).thenReturn(Optional.empty());
        when(repository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));

        new BootstrapAdminService(
                        jdbcTemplate,
                        repository,
                        passwordHashService,
                        allowedPasswordPolicy(),
                        roleService,
                        applicationIdentity(),
                        tenantScopeService())
                .createInitialAdmin("admin@example.com", "admin-password");

        ArgumentCaptor<UserEntity> userCaptor = forClass(UserEntity.class);
        verify(repository).saveAndFlush(userCaptor.capture());
        UserEntity admin = userCaptor.getValue();
        assertEquals("admin@example.com", admin.getEmail());
        assertTrue(admin.isEmailVerified());
        assertTrue(passwordHashService.matches("admin-password", admin.getPassword()));
        verify(roleService).assignInitialRoles(admin.getId(), TENANT_ID, List.of("ADMIN"));
    }

    @Test
    void createsSharedBootstrapAccountAsPlatformAdminWithoutDefaultTenantMembership() {
        UserRepository repository = mock(UserRepository.class);
        UserRoleService roleService = mock(UserRoleService.class);
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        TenantScopeService tenantScope = tenantScopeService();
        when(tenantScope.isSharedMode()).thenReturn(true);
        when(repository.findGlobalByEmail("admin@example.com")).thenReturn(Optional.empty());
        when(repository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));

        new BootstrapAdminService(
                        jdbcTemplate,
                        repository,
                        new PasswordHashService("ARGON2"),
                        allowedPasswordPolicy(),
                        roleService,
                        applicationIdentity(),
                        tenantScope)
                .createInitialAdmin("admin@example.com", "admin-password");

        verify(jdbcTemplate).update(
                org.mockito.ArgumentMatchers.contains("javara_platform_administrators"),
                (Object) org.mockito.ArgumentMatchers.any());
        verify(roleService, never()).assignInitialRoles(
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(), any());
    }

    // Verifies that bootstrap refuses to promote an existing regular user.
    @Test
    void refusesToPromoteAnExistingUser() {
        UserRepository repository = mock(UserRepository.class);
        UserRoleService roleService = mock(UserRoleService.class);
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        UserEntity existing = new UserEntity();
        when(repository.findGlobalByEmail("user@example.com")).thenReturn(Optional.of(existing));

        assertThrows(
                IllegalStateException.class,
                () -> new BootstrapAdminService(
                                jdbcTemplate,
                                repository,
                                new PasswordHashService("ARGON2"),
                                allowedPasswordPolicy(),
                                roleService,
                                applicationIdentity(),
                                tenantScopeService())
                        .createInitialAdmin("user@example.com", "admin-password"));
        verify(repository, never()).saveAndFlush(existing);
    }

    // Verifies that repeating bootstrap for the same ADMIN does not change the stored account.
    @Test
    void existingAdminMakesBootstrapIdempotent() {
        UserRepository repository = mock(UserRepository.class);
        UserRoleService roleService = mock(UserRoleService.class);
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        UserEntity existing = new UserEntity();
        when(repository.findGlobalByEmail("admin@example.com")).thenReturn(Optional.of(existing));
        when(repository.hasPermission(null, "users:manage", TENANT_ID)).thenReturn(true);

        new BootstrapAdminService(
                        jdbcTemplate,
                        repository,
                        new PasswordHashService("ARGON2"),
                        allowedPasswordPolicy(),
                        roleService,
                        applicationIdentity(),
                        tenantScopeService())
                .createInitialAdmin("admin@example.com", "admin-password");

        verify(repository, never()).saveAndFlush(existing);
    }

    @Test
    void refusesCommonOrBreachedBootstrapPassword() {
        UserRepository repository = mock(UserRepository.class);
        UserRoleService roleService = mock(UserRoleService.class);
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        PasswordPolicyService policy = mock(PasswordPolicyService.class);
        when(repository.findGlobalByEmail("admin@example.com")).thenReturn(Optional.empty());
        when(policy.isPasswordAllowed("compromised-password")).thenReturn(false);

        assertThrows(
                IllegalStateException.class,
                () -> new BootstrapAdminService(
                                jdbcTemplate,
                                repository,
                                new PasswordHashService("ARGON2"),
                                policy,
                                roleService,
                                applicationIdentity(),
                                tenantScopeService())
                        .createInitialAdmin("admin@example.com", "compromised-password"));

        verify(repository, never()).saveAndFlush(org.mockito.ArgumentMatchers.any());
    }

    private static ApplicationIdentityProperties applicationIdentity() {
        return new ApplicationIdentityProperties("Test Application");
    }
}
