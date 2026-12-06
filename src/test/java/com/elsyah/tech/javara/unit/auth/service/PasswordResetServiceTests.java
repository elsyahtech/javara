package com.elsyah.tech.javara.unit.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import com.elsyah.tech.javara.entity.auth.PasswordResetTokenEntity;
import com.elsyah.tech.javara.entity.user.AuthenticationSource;
import com.elsyah.tech.javara.entity.user.UserEntity;
import com.elsyah.tech.javara.middleware.tenancy.TenantScopeService;
import com.elsyah.tech.javara.repository.auth.AdminPasswordResetAuditRepository;
import com.elsyah.tech.javara.repository.auth.PasswordResetTokenRepository;
import com.elsyah.tech.javara.repository.user.UserRepository;
import com.elsyah.tech.javara.service.auth.PasswordResetService;
import com.elsyah.tech.javara.service.auth.SessionRevocationService;
import com.elsyah.tech.javara.service.auth.SuspiciousAuthenticationService;
import com.elsyah.tech.javara.service.common.ServiceResult;
import com.elsyah.tech.javara.service.email.EmailNotificationService;
import com.elsyah.tech.javara.service.user.PasswordPolicyService;
import com.elsyah.tech.javara.utils.security.PasswordHashService;

class PasswordResetServiceTests {
    private static final Instant NOW = Instant.parse("2026-12-07T01:12:00Z");

    @Test
    void completeResetChangesCredentialConsumesTokenRevokesSessionsAndNotifies() {
        UUID userId = UUID.randomUUID();
        String rawToken = "A".repeat(43);
        PasswordResetTokenEntity token = new PasswordResetTokenEntity();
        token.setId(UUID.randomUUID());
        token.setUserId(userId);
        token.setExpiresAt(NOW.plusSeconds(3600));

        UserEntity user = new UserEntity();
        user.setId(userId);
        user.setEmail("person@example.com");
        user.setPassword(new PasswordHashService().encode("old-password-123"));
        user.setIsActive(true);
        user.setEmailVerified(true);
        user.setAuthenticationSource(AuthenticationSource.LOCAL);

        UserRepository userRepository = mock(UserRepository.class);
        PasswordResetTokenRepository tokenRepository =
                mock(PasswordResetTokenRepository.class);
        AdminPasswordResetAuditRepository auditRepository =
                mock(AdminPasswordResetAuditRepository.class);
        SessionRevocationService sessionRevocationService =
                mock(SessionRevocationService.class);
        PasswordHashService passwordHashService = new PasswordHashService();
        PasswordPolicyService passwordPolicyService = mock(PasswordPolicyService.class);
        EmailNotificationService emailNotificationService =
                mock(EmailNotificationService.class);
        SuspiciousAuthenticationService suspiciousAuthenticationService =
                mock(SuspiciousAuthenticationService.class);

        when(tokenRepository.findByTokenHash(any())).thenReturn(Optional.of(token));
        when(tokenRepository.findByTokenHashForUpdate(any())).thenReturn(Optional.of(token));
        when(userRepository.findByIdForUpdate(userId)).thenReturn(Optional.of(user));
        when(passwordPolicyService.isPasswordAllowed("new-password-123")).thenReturn(true);

        PasswordResetService service = new PasswordResetService(
                userRepository,
                tokenRepository,
                auditRepository,
                sessionRevocationService,
                passwordHashService,
                passwordPolicyService,
                emailNotificationService,
                suspiciousAuthenticationService,
                Clock.fixed(NOW, ZoneOffset.UTC),
                mock(TenantScopeService.class));

        ServiceResult<Void> result =
                service.completeReset(rawToken, "new-password-123");

        assertEquals(HttpStatus.OK, result.status());
        assertTrue(passwordHashService.matches("new-password-123", user.getPassword()));
        assertFalse(passwordHashService.matches("old-password-123", user.getPassword()));
        assertNotNull(token.getConsumedAt());
        assertEquals(NOW, token.getConsumedAt());
        verify(userRepository).saveAndFlush(user);
        verify(sessionRevocationService).revokeAllForUser(userId, NOW);
        verify(tokenRepository).save(token);
        verify(auditRepository).save(any());
        verify(emailNotificationService).passwordChanged("person@example.com");
        verify(suspiciousAuthenticationService).resetFailedAuthentication(user);
        verify(suspiciousAuthenticationService).securityChange(user, "password was changed");
    }

    @Test
    void completeResetRejectsInvalidTokenWithoutMutation() {
        UserRepository userRepository = mock(UserRepository.class);
        PasswordResetTokenRepository tokenRepository =
                mock(PasswordResetTokenRepository.class);
        SessionRevocationService sessionRevocationService =
                mock(SessionRevocationService.class);
        EmailNotificationService emailNotificationService =
                mock(EmailNotificationService.class);

        when(tokenRepository.findByTokenHash(any())).thenReturn(Optional.empty());

        PasswordResetService service = new PasswordResetService(
                userRepository,
                tokenRepository,
                mock(AdminPasswordResetAuditRepository.class),
                sessionRevocationService,
                new PasswordHashService(),
                mock(PasswordPolicyService.class),
                emailNotificationService,
                mock(SuspiciousAuthenticationService.class),
                Clock.fixed(NOW, ZoneOffset.UTC),
                mock(TenantScopeService.class));

        ServiceResult<Void> result =
                service.completeReset("A".repeat(43), "new-password-123");

        assertEquals(HttpStatus.BAD_REQUEST, result.status());
        verify(userRepository, never()).saveAndFlush(any());
        verify(sessionRevocationService, never()).revokeAllForUser(any(), any());
        verify(emailNotificationService, never()).passwordChanged(any());
    }
}
