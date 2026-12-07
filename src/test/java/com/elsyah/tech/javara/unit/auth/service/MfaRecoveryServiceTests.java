package com.elsyah.tech.javara.unit.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;

import com.elsyah.tech.javara.entity.auth.AdminMfaRecoveryAuditEntity;
import com.elsyah.tech.javara.entity.auth.MfaMethod;
import com.elsyah.tech.javara.entity.auth.MfaRecoveryTokenEntity;
import com.elsyah.tech.javara.entity.user.AuthenticationSource;
import com.elsyah.tech.javara.entity.user.UserEntity;
import com.elsyah.tech.javara.middleware.security.MfaProfile;
import com.elsyah.tech.javara.middleware.security.MfaProperties;
import com.elsyah.tech.javara.middleware.security.MfaRecoveryMode;
import com.elsyah.tech.javara.middleware.tenancy.TenantScopeService;
import com.elsyah.tech.javara.repository.auth.AdminMfaRecoveryAuditRepository;
import com.elsyah.tech.javara.repository.auth.MfaRecoveryTokenRepository;
import com.elsyah.tech.javara.repository.user.UserRepository;
import com.elsyah.tech.javara.service.auth.MfaRecoveryService;
import com.elsyah.tech.javara.service.auth.MfaService;
import com.elsyah.tech.javara.service.auth.SessionRevocationService;
import com.elsyah.tech.javara.service.common.ServiceResult;
import com.elsyah.tech.javara.service.email.EmailNotificationService;
import com.elsyah.tech.javara.utils.security.PasswordHashService;

class MfaRecoveryServiceTests {
    private static final Instant NOW = Instant.parse("2026-12-08T00:00:00Z");
    private static final UUID TENANT_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID ADMIN_ID = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID TARGET_ID = UUID.fromString("00000000-0000-0000-0000-000000000003");
    private static final String RAW_TOKEN = "A".repeat(43);

    @Test
    void adminResetRejectsWhenAdminAssistedModeIsDisabled() {
        TestContext context = context(MfaRecoveryMode.EMAIL_LINK);

        ServiceResult<Void> result =
                context.service().adminReset(ADMIN_ID, TARGET_ID, "password", "CASE-1");

        assertEquals(HttpStatus.FORBIDDEN, result.status());
        verifyNoInteractions(
                context.userRepository(),
                context.tokenRepository(),
                context.auditRepository(),
                context.mfaService(),
                context.sessionRevocationService(),
                context.passwordHashService(),
                context.emailNotificationService());
    }

    @Test
    void adminResetRejectsAnAdminWithoutTheRecoveryPermission() {
        TestContext context = context(MfaRecoveryMode.ADMIN_ASSISTED);
        prepareAdminAndTarget(context);
        when(context.userRepository().hasPermission(ADMIN_ID, "mfa-recovery:manage", TENANT_ID))
                .thenReturn(false);

        ServiceResult<Void> result =
                context.service().adminReset(ADMIN_ID, TARGET_ID, "password", "CASE-2");

        assertEquals(HttpStatus.UNAUTHORIZED, result.status());
        verify(context.userRepository(), never()).saveAndFlush(any());
        verify(context.mfaService(), never()).resetForRecovery(any());
        verify(context.tokenRepository(), never()).deleteByUserId(any());
        verify(context.auditRepository(), never()).save(any());
        verify(context.emailNotificationService(), never())
                .mfaRecoveryAdminResetNotice(any());
    }

    @Test
    void adminResetRejectsAnAdminWithAnInvalidCurrentPassword() {
        TestContext context = context(MfaRecoveryMode.ADMIN_ASSISTED);
        prepareAdminAndTarget(context);
        when(context.passwordHashService().matches("password", "encoded-password"))
                .thenReturn(false);

        ServiceResult<Void> result =
                context.service().adminReset(ADMIN_ID, TARGET_ID, "password", "CASE-2");

        assertEquals(HttpStatus.UNAUTHORIZED, result.status());
        verify(context.mfaService(), never()).resetForRecovery(any());
        verify(context.tokenRepository(), never()).deleteByUserId(any());
        verify(context.auditRepository(), never()).save(any());
    }

    @Test
    void adminResetRejectsSharedTenancyBeforeLookingUpUsers() {
        TestContext context = context(MfaRecoveryMode.BOTH);
        when(context.tenantScopeService().isSharedMode()).thenReturn(true);

        ServiceResult<Void> result =
                context.service().adminReset(ADMIN_ID, TARGET_ID, "password", "CASE-2");

        assertEquals(HttpStatus.FORBIDDEN, result.status());
        verifyNoInteractions(
                context.userRepository(),
                context.tokenRepository(),
                context.auditRepository(),
                context.mfaService(),
                context.sessionRevocationService(),
                context.passwordHashService(),
                context.emailNotificationService());
    }

    @Test
    void adminResetDelegatesFactorResetAndRecordsAuditAndNotice() {
        TestContext context = context(MfaRecoveryMode.ADMIN_ASSISTED);
        prepareAdminAndTarget(context);
        when(context.mfaService().resetForRecovery(TARGET_ID)).thenReturn(success());

        ServiceResult<Void> result = context.service().adminReset(
                ADMIN_ID, TARGET_ID, "password", " CASE-3 ");

        assertEquals(HttpStatus.ACCEPTED, result.status());
        verify(context.mfaService()).resetForRecovery(TARGET_ID);
        verify(context.tokenRepository()).deleteByUserId(TARGET_ID);
        verify(context.emailNotificationService())
                .mfaRecoveryAdminResetNotice("target@example.com");

        ArgumentCaptor<AdminMfaRecoveryAuditEntity> auditCaptor =
                ArgumentCaptor.forClass(AdminMfaRecoveryAuditEntity.class);
        verify(context.auditRepository()).save(auditCaptor.capture());
        assertEquals(ADMIN_ID, auditCaptor.getValue().getActorUserId());
        assertEquals(TARGET_ID, auditCaptor.getValue().getTargetUserId());
        assertEquals("ADMIN_RESET", auditCaptor.getValue().getAction());
        assertEquals("CASE-3", auditCaptor.getValue().getSupportCaseReference());
        assertEquals(NOW, auditCaptor.getValue().getCreatedAt());
    }

    @Test
    void adminResetDoesNotDeleteTokensOrNotifyWhenFactorResetFails() {
        TestContext context = context(MfaRecoveryMode.ADMIN_ASSISTED);
        prepareAdminAndTarget(context);
        when(context.mfaService().resetForRecovery(TARGET_ID))
                .thenReturn(new ServiceResult<>(null, HttpStatus.CONFLICT, "Unavailable"));

        ServiceResult<Void> result =
                context.service().adminReset(ADMIN_ID, TARGET_ID, "password", "CASE-3");

        assertEquals(HttpStatus.CONFLICT, result.status());
        verify(context.tokenRepository(), never()).deleteByUserId(any());
        verify(context.auditRepository(), never()).save(any());
        verify(context.emailNotificationService(), never())
                .mfaRecoveryAdminResetNotice(any());
    }

    @Test
    void emailLinkAuthorizationStoresHashedExpiringTokenAndRevokesSessions()
            throws Exception {
        TestContext context = context(MfaRecoveryMode.EMAIL_LINK);
        prepareAdminAndTarget(context);
        when(context.emailNotificationService().isEnabled()).thenReturn(true);

        ServiceResult<Void> result = context.service().authorizeEmailRecovery(
                ADMIN_ID, TARGET_ID, "password", " CASE-4 ");

        assertEquals(HttpStatus.ACCEPTED, result.status());
        ArgumentCaptor<MfaRecoveryTokenEntity> tokenCaptor =
                ArgumentCaptor.forClass(MfaRecoveryTokenEntity.class);
        verify(context.tokenRepository()).save(tokenCaptor.capture());
        MfaRecoveryTokenEntity storedToken = tokenCaptor.getValue();

        ArgumentCaptor<String> rawTokenCaptor = ArgumentCaptor.forClass(String.class);
        verify(context.emailNotificationService())
                .mfaRecoveryLink(
                        eq("target@example.com"),
                        rawTokenCaptor.capture(),
                        eq(Duration.ofMinutes(15)));
        String rawToken = rawTokenCaptor.getValue();
        assertTrue(rawToken.matches("[A-Za-z0-9_-]{43}"));
        assertEquals(sha256(rawToken), storedToken.getTokenHash());
        assertNotEquals(rawToken, storedToken.getTokenHash());
        assertEquals(TARGET_ID, storedToken.getUserId());
        assertEquals(ADMIN_ID, storedToken.getAuthorizedBy());
        assertEquals("CASE-4", storedToken.getSupportCaseReference());
        assertEquals(NOW, storedToken.getCreatedAt());
        assertEquals(NOW.plus(Duration.ofMinutes(15)), storedToken.getExpiresAt());
        assertNull(storedToken.getConsumedAt());
        verify(context.tokenRepository()).deleteByUserId(TARGET_ID);
        verify(context.sessionRevocationService()).revokeAllForUser(TARGET_ID, NOW);
        verify(context.auditRepository()).save(any());
    }

    @Test
    void emailLinkAuthorizationDoesNotChangeAccountWhenDeliveryIsUnavailable() {
        TestContext context = context(MfaRecoveryMode.EMAIL_LINK);
        prepareAdminAndTarget(context);
        when(context.emailNotificationService().isEnabled()).thenReturn(false);

        ServiceResult<Void> result = context.service().authorizeEmailRecovery(
                ADMIN_ID, TARGET_ID, "password", "CASE-5");

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, result.status());
        verify(context.tokenRepository(), never()).save(any());
        verify(context.sessionRevocationService(), never()).revokeAllForUser(any(), any());
        verify(context.auditRepository(), never()).save(any());
        verify(context.emailNotificationService(), never())
                .mfaRecoveryLink(any(), any(), any());
    }

    @Test
    void emailLinkAuthorizationRejectsWhenEmailLinkModeIsDisabled() {
        TestContext context = context(MfaRecoveryMode.ADMIN_ASSISTED);

        ServiceResult<Void> result = context.service().authorizeEmailRecovery(
                ADMIN_ID, TARGET_ID, "password", "CASE-5");

        assertEquals(HttpStatus.FORBIDDEN, result.status());
        verifyNoInteractions(
                context.userRepository(),
                context.tokenRepository(),
                context.auditRepository(),
                context.mfaService(),
                context.sessionRevocationService(),
                context.passwordHashService(),
                context.emailNotificationService());
    }

    @Test
    void completeEmailRecoveryConsumesTokenResetsFactorsAndRecordsAudit()
            throws Exception {
        TestContext context = context(MfaRecoveryMode.EMAIL_LINK);
        UserEntity target = recoverableTarget();
        MfaRecoveryTokenEntity token = tokenFor(RAW_TOKEN, target.getId());
        when(context.tokenRepository().findByTokenHash(sha256(RAW_TOKEN)))
                .thenReturn(Optional.of(token));
        when(context.userRepository().findByIdForUpdate(TARGET_ID))
                .thenReturn(Optional.of(target));
        when(context.tokenRepository().findByTokenHashForUpdate(sha256(RAW_TOKEN)))
                .thenReturn(Optional.of(token));
        when(context.mfaService().resetForRecovery(TARGET_ID)).thenReturn(success());

        ServiceResult<Void> result = context.service().completeEmailRecovery(RAW_TOKEN);

        assertEquals(HttpStatus.OK, result.status());
        assertEquals(NOW, token.getConsumedAt());
        verify(context.mfaService()).resetForRecovery(TARGET_ID);
        verify(context.emailNotificationService())
                .mfaRecoveryCompletedNotice("target@example.com");

        ArgumentCaptor<AdminMfaRecoveryAuditEntity> auditCaptor =
                ArgumentCaptor.forClass(AdminMfaRecoveryAuditEntity.class);
        verify(context.auditRepository()).save(auditCaptor.capture());
        assertEquals("EMAIL_LINK_COMPLETED", auditCaptor.getValue().getAction());
        assertEquals(TARGET_ID, auditCaptor.getValue().getActorUserId());
        assertEquals(TARGET_ID, auditCaptor.getValue().getTargetUserId());
        assertEquals("CASE-6", auditCaptor.getValue().getSupportCaseReference());
        assertEquals(NOW, auditCaptor.getValue().getCreatedAt());
    }

    @Test
    void completeEmailRecoveryRejectsExpiredAndConsumedTokensWithoutReset()
            throws Exception {
        assertInvalidTokenWithoutReset(tokenFor(RAW_TOKEN, TARGET_ID, NOW.minusSeconds(1), null));
        assertInvalidTokenWithoutReset(
                tokenFor(RAW_TOKEN, TARGET_ID, NOW.plusSeconds(60), NOW.minusSeconds(1)));
    }

    @Test
    void completeEmailRecoveryRejectsMalformedTokenWithoutLookingUpRecords() {
        TestContext context = context(MfaRecoveryMode.EMAIL_LINK);

        ServiceResult<Void> result = context.service().completeEmailRecovery("invalid-token");

        assertEquals(HttpStatus.BAD_REQUEST, result.status());
        verifyNoInteractions(context.tokenRepository(), context.userRepository());
        verify(context.mfaService(), never()).resetForRecovery(any());
    }

    @Test
    void completeEmailRecoveryRejectsWhenEmailLinkModeIsDisabled() {
        TestContext context = context(MfaRecoveryMode.ADMIN_ASSISTED);

        ServiceResult<Void> result = context.service().completeEmailRecovery(RAW_TOKEN);

        assertEquals(HttpStatus.BAD_REQUEST, result.status());
        verifyNoInteractions(context.tokenRepository(), context.userRepository());
        verify(context.mfaService(), never()).resetForRecovery(any());
    }

    private void assertInvalidTokenWithoutReset(MfaRecoveryTokenEntity token)
            throws Exception {
        TestContext context = context(MfaRecoveryMode.EMAIL_LINK);
        UserEntity target = recoverableTarget();
        String tokenHash = sha256(RAW_TOKEN);
        Instant originalExpiresAt = token.getExpiresAt();
        Instant originalConsumedAt = token.getConsumedAt();
        when(context.tokenRepository().findByTokenHash(tokenHash))
                .thenReturn(Optional.of(token));
        when(context.userRepository().findByIdForUpdate(TARGET_ID))
                .thenReturn(Optional.of(target));
        when(context.tokenRepository().findByTokenHashForUpdate(tokenHash))
                .thenReturn(Optional.of(token));

        ServiceResult<Void> result = context.service().completeEmailRecovery(RAW_TOKEN);

        assertEquals(HttpStatus.BAD_REQUEST, result.status());
        verify(context.mfaService(), never()).resetForRecovery(any());
        verify(context.auditRepository(), never()).save(any());
        verify(context.emailNotificationService(), never())
                .mfaRecoveryCompletedNotice(any());
        assertEquals(originalExpiresAt, token.getExpiresAt());
        assertEquals(originalConsumedAt, token.getConsumedAt());
    }

    private TestContext context(MfaRecoveryMode recoveryMode) {
        UserRepository userRepository = mock(UserRepository.class);
        MfaRecoveryTokenRepository tokenRepository =
                mock(MfaRecoveryTokenRepository.class);
        AdminMfaRecoveryAuditRepository auditRepository =
                mock(AdminMfaRecoveryAuditRepository.class);
        MfaService mfaService = mock(MfaService.class);
        SessionRevocationService sessionRevocationService =
                mock(SessionRevocationService.class);
        PasswordHashService passwordHashService =
                mock(PasswordHashService.class);
        EmailNotificationService emailNotificationService =
                mock(EmailNotificationService.class);
        TenantScopeService tenantScopeService = mock(TenantScopeService.class);
        MfaProperties properties = new MfaProperties(
                true,
                false,
                MfaProfile.STANDARD,
                MfaMethod.EMAIL_OTP,
                Set.of(MfaMethod.EMAIL_OTP),
                Duration.ofMinutes(5),
                5,
                "localhost",
                Set.of("http://localhost:8080"),
                recoveryMode);
        MfaRecoveryService service = new MfaRecoveryService(
                properties,
                userRepository,
                tokenRepository,
                auditRepository,
                mfaService,
                sessionRevocationService,
                passwordHashService,
                emailNotificationService,
                tenantScopeService,
                Clock.fixed(NOW, ZoneOffset.UTC));
        return new TestContext(
                service,
                userRepository,
                tokenRepository,
                auditRepository,
                mfaService,
                sessionRevocationService,
                passwordHashService,
                emailNotificationService,
                tenantScopeService);
    }

    private void prepareAdminAndTarget(TestContext context) {
        UserEntity admin = new UserEntity();
        admin.setId(ADMIN_ID);
        admin.setIsActive(true);
        admin.setAuthenticationSource(AuthenticationSource.LOCAL);
        admin.setPassword("encoded-password");

        UserEntity target = recoverableTarget();

        when(context.tenantScopeService().isSharedMode()).thenReturn(false);
        when(context.tenantScopeService().requireTenantId()).thenReturn(TENANT_ID);
        when(context.userRepository().findMemberByIdForUpdate(
                        any(UUID.class), eq(TENANT_ID)))
                .thenAnswer(invocation -> {
                    UUID userId = invocation.getArgument(0);
                    if (ADMIN_ID.equals(userId)) {
                        return Optional.of(admin);
                    }
                    if (TARGET_ID.equals(userId)) {
                        return Optional.of(target);
                    }
                    return Optional.empty();
                });
        when(context.userRepository().hasPermission(
                        ADMIN_ID, "mfa-recovery:manage", TENANT_ID))
                .thenReturn(true);
        when(context.passwordHashService().matches("password", "encoded-password"))
                .thenReturn(true);
    }

    private static UserEntity recoverableTarget() {
        UserEntity target = new UserEntity();
        target.setId(TARGET_ID);
        target.setEmail("target@example.com");
        target.setIsActive(true);
        target.setEmailVerified(true);
        target.setAuthenticationSource(AuthenticationSource.LOCAL);
        return target;
    }

    private static MfaRecoveryTokenEntity tokenFor(String rawToken, UUID userId)
            throws Exception {
        return tokenFor(rawToken, userId, NOW.plus(Duration.ofMinutes(15)), null);
    }

    private static MfaRecoveryTokenEntity tokenFor(
            String rawToken, UUID userId, Instant expiresAt, Instant consumedAt)
            throws Exception {
        MfaRecoveryTokenEntity token = new MfaRecoveryTokenEntity();
        token.setId(UUID.randomUUID());
        token.setUserId(userId);
        token.setAuthorizedBy(ADMIN_ID);
        token.setTokenHash(sha256(rawToken));
        token.setSupportCaseReference("CASE-6");
        token.setCreatedAt(NOW);
        token.setExpiresAt(expiresAt);
        token.setConsumedAt(consumedAt);
        return token;
    }

    private static String sha256(String rawToken) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest(rawToken.getBytes(StandardCharsets.UTF_8));
        return HexFormat.of().formatHex(digest);
    }

    private static ServiceResult<Void> success() {
        return new ServiceResult<>(null, HttpStatus.OK, "Reset");
    }

    private record TestContext(
            MfaRecoveryService service,
            UserRepository userRepository,
            MfaRecoveryTokenRepository tokenRepository,
            AdminMfaRecoveryAuditRepository auditRepository,
            MfaService mfaService,
            SessionRevocationService sessionRevocationService,
            PasswordHashService passwordHashService,
            EmailNotificationService emailNotificationService,
            TenantScopeService tenantScopeService) {}
}
