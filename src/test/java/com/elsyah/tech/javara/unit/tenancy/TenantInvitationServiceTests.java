package com.elsyah.tech.javara.unit.tenancy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import java.sql.ResultSet;
import java.sql.Timestamp;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import com.elsyah.tech.javara.entity.user.UserEntity;
import com.elsyah.tech.javara.middleware.tenancy.TenantScopeService;
import com.elsyah.tech.javara.repository.user.UserRepository;
import com.elsyah.tech.javara.request.tenancy.TenantInvitationRequest;
import com.elsyah.tech.javara.service.email.EmailNotificationService;
import com.elsyah.tech.javara.service.tenancy.TenantInvitationService;
import com.elsyah.tech.javara.service.user.PasswordPolicyService;
import com.elsyah.tech.javara.service.user.UserRoleService;
import com.elsyah.tech.javara.utils.security.PasswordHashService;

class TenantInvitationServiceTests {
    private static final UUID TENANT_ID = UUID.randomUUID();
    private static final Instant NOW = Instant.parse("2026-11-29T00:00:00Z");

    @Test
    void invitationStoresOnlyTokenHashAndSendsRawTokenByEmail() throws Exception {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        UserRepository userRepository = mock(UserRepository.class);
        UserRoleService userRoleService = mock(UserRoleService.class);
        TenantScopeService tenantScopeService = mock(TenantScopeService.class);
        EmailNotificationService emailNotifications = mock(EmailNotificationService.class);
        when(tenantScopeService.requireTenantId()).thenReturn(TENANT_ID);
        when(emailNotifications.isEnabled()).thenReturn(true);
        when(jdbcTemplate.queryForObject(
                        contains("identity_model"), eq(String.class), eq(TENANT_ID)))
                .thenReturn("GLOBAL");
        when(jdbcTemplate.queryForObject(anyString(), eq(Boolean.class), eq("USER")))
                .thenReturn(true);
        when(jdbcTemplate.queryForObject(
                        contains("display_name"), eq(String.class), eq(TENANT_ID)))
                .thenReturn("Acme");
        when(userRepository.findByEmailForUpdate("member@example.test", null))
                .thenReturn(Optional.empty());
        when(jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(1);

        TenantInvitationService service = service(
                jdbcTemplate, userRepository, userRoleService, tenantScopeService, emailNotifications);

        var response = service.invite(
                new TenantInvitationRequest("member@example.test", "USER"), UUID.randomUUID());

        ArgumentCaptor<String> tokenCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailNotifications).tenantInvitation(
                eq("member@example.test"), eq("Acme"), eq("USER"), tokenCaptor.capture(), any());
        ArgumentCaptor<Object[]> arguments = ArgumentCaptor.forClass(Object[].class);
        verify(jdbcTemplate, org.mockito.Mockito.times(2)).update(anyString(), arguments.capture());
        List<Object[]> capturedArguments = arguments.getAllValues();
        assertEquals(Timestamp.from(NOW), capturedArguments.get(0)[0]);
        assertEquals(
                Timestamp.from(NOW.plus(Duration.ofDays(7))),
                capturedArguments.get(1)[5]);
        String storedTokenHash = (String) capturedArguments.get(1)[3];
        assertEquals(sha256(tokenCaptor.getValue()), storedTokenHash);
        assertFalse(tokenCaptor.getValue().equals(storedTokenHash));
        assertNotNull(response.id());
    }

    @Test
    void invitationAcceptanceCreatesVerifiedMemberAndAssignsInvitedRole() throws Exception {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        UserRepository userRepository = mock(UserRepository.class);
        UserRoleService userRoleService = mock(UserRoleService.class);
        TenantScopeService tenantScopeService = mock(TenantScopeService.class);
        EmailNotificationService emailNotifications = mock(EmailNotificationService.class);
        String rawToken = "single-use-invitation-token";
        UUID invitationId = UUID.randomUUID();
        UUID invitedTenantId = UUID.randomUUID();
        when(userRepository.findByEmailForUpdate("admin@example.test", null))
                .thenReturn(Optional.empty());
        when(userRepository.saveAndFlush(any(UserEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(jdbcTemplate.queryForObject(anyString(), eq(Boolean.class), eq(invitedTenantId)))
                .thenReturn(true);
        when(jdbcTemplate.queryForObject(anyString(), eq(Boolean.class), eq("TENANT_ADMIN")))
                .thenReturn(true);
        when(jdbcTemplate.update(contains("SET accepted_at"), any(Object[].class))).thenReturn(1);
        doAnswer(invocation -> {
            RowMapper<?> mapper = invocation.getArgument(1);
            ResultSet resultSet = mock(ResultSet.class);
            when(resultSet.getObject("id", UUID.class)).thenReturn(invitationId);
            when(resultSet.getObject("tenant_id", UUID.class)).thenReturn(invitedTenantId);
            when(resultSet.getString("email")).thenReturn("admin@example.test");
            when(resultSet.getString("role_key")).thenReturn("TENANT_ADMIN");
            when(resultSet.getTimestamp("expires_at"))
                    .thenReturn(Timestamp.from(NOW.plusSeconds(3600)));
            when(resultSet.getTimestamp("accepted_at")).thenReturn(null);
            when(resultSet.getTimestamp("revoked_at")).thenReturn(null);
            when(resultSet.getString("tenant_key")).thenReturn("acme");
            when(resultSet.getString("identity_model")).thenReturn("GLOBAL");
            return List.of(mapper.mapRow(resultSet, 0));
        }).when(jdbcTemplate).query(anyString(), any(RowMapper.class), any(Object[].class));

        TenantInvitationService service = new TenantInvitationService(
                jdbcTemplate,
                userRepository,
                userRoleService,
                tenantScopeService,
                new PasswordHashService("ARGON2"),
                allowedPasswordPolicy(),
                emailNotifications,
                Clock.fixed(NOW, ZoneOffset.UTC));

        var accepted = service.accept(rawToken, "valid-secure-password");

        ArgumentCaptor<UserEntity> userCaptor = ArgumentCaptor.forClass(UserEntity.class);
        verify(userRepository).saveAndFlush(userCaptor.capture());
        UserEntity createdUser = userCaptor.getValue();
        assertTrue(createdUser.isEmailVerified());
        assertEquals("admin@example.test", createdUser.getEmail());
        verify(userRoleService).assignInitialRoles(
                createdUser.getId(), invitedTenantId, List.of("TENANT_ADMIN"));
        ArgumentCaptor<Object[]> acceptedArguments = ArgumentCaptor.forClass(Object[].class);
        verify(jdbcTemplate).update(contains("SET accepted_at"), acceptedArguments.capture());
        assertEquals(Timestamp.from(NOW), acceptedArguments.getValue()[0]);
        assertEquals(Timestamp.from(NOW), acceptedArguments.getValue()[2]);
        assertEquals(invitedTenantId, accepted.tenantId());
        assertEquals("acme", accepted.tenantKey());
    }

    private static TenantInvitationService service(
            JdbcTemplate jdbcTemplate,
            UserRepository userRepository,
            UserRoleService userRoleService,
            TenantScopeService tenantScopeService,
            EmailNotificationService emailNotifications) {
        return new TenantInvitationService(
                jdbcTemplate,
                userRepository,
                userRoleService,
                tenantScopeService,
                new PasswordHashService("ARGON2"),
                allowedPasswordPolicy(),
                emailNotifications,
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private static PasswordPolicyService allowedPasswordPolicy() {
        PasswordPolicyService passwordPolicyService = mock(PasswordPolicyService.class);
        when(passwordPolicyService.isPasswordAllowed(anyString())).thenReturn(true);
        return passwordPolicyService;
    }

    private static String sha256(String value) throws Exception {
        return HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256")
                        .digest(value.getBytes(StandardCharsets.UTF_8)));
    }
}
