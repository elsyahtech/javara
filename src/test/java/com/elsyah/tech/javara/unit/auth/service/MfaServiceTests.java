package com.elsyah.tech.javara.unit.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.security.web.webauthn.jackson.WebauthnJacksonModule;
import org.springframework.security.web.webauthn.management.PublicKeyCredentialUserEntityRepository;
import org.springframework.security.web.webauthn.management.RelyingPartyAuthenticationRequest;
import org.springframework.security.web.webauthn.management.WebAuthnRelyingPartyOperations;
import org.springframework.security.web.webauthn.management.UserCredentialRepository;

import com.elsyah.tech.javara.entity.auth.MfaChallengeEntity;
import com.elsyah.tech.javara.entity.auth.MfaChallengePurpose;
import com.elsyah.tech.javara.entity.auth.MfaMethod;
import com.elsyah.tech.javara.entity.auth.UserMfaMethodEntity;
import com.elsyah.tech.javara.entity.user.UserEntity;
import com.elsyah.tech.javara.middleware.security.JwtProperties;
import com.elsyah.tech.javara.middleware.security.MfaProfile;
import com.elsyah.tech.javara.middleware.security.MfaProperties;
import com.elsyah.tech.javara.repository.auth.MfaChallengeRepository;
import com.elsyah.tech.javara.repository.auth.UserMfaMethodRepository;
import com.elsyah.tech.javara.repository.user.UserRepository;
import com.elsyah.tech.javara.response.auth.MfaStatusResponse;
import com.elsyah.tech.javara.service.auth.MfaLoginCompletion;
import com.elsyah.tech.javara.service.auth.MfaOtpDeliveryChannel;
import com.elsyah.tech.javara.service.auth.MfaRecoveryRequiredEvent;
import com.elsyah.tech.javara.service.auth.MfaService;
import com.elsyah.tech.javara.service.auth.SessionRevocationService;
import com.elsyah.tech.javara.service.auth.SuspiciousAuthenticationService;
import com.elsyah.tech.javara.service.email.EmailNotificationService;
import com.elsyah.tech.javara.utils.security.PasswordHashService;

import com.webauthn4j.util.exception.WebAuthnException;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

class MfaServiceTests {
    private static final Instant NOW = Instant.parse("2026-11-30T00:00:00Z");
    private static final int MAX_ATTEMPTS = 5;

    @Test
    void phishingResistantRiskStepUpRequiresAnExistingAuthenticatorAndPublishesRecoveryEvent() {
        UUID userId = UUID.randomUUID();
        UserMfaMethodRepository methodRepository = mock(UserMfaMethodRepository.class);
        when(methodRepository.findAllByUserIdAndEnabledTrueOrderByCreatedAtAsc(userId))
                .thenReturn(List.of());
        ApplicationEventPublisher eventPublisher = mock(ApplicationEventPublisher.class);
        MfaService service = service(
                new MfaProperties(
                        true,
                        true,
                        MfaProfile.PHISHING_RESISTANT,
                        MfaMethod.WEBAUTHN,
                        Set.of(MfaMethod.WEBAUTHN),
                        Duration.ofMinutes(5),
                        5,
                        "auth.example.com",
                        Set.of("https://app.example.com")),
                mock(MfaChallengeRepository.class),
                methodRepository,
                mock(UserRepository.class),
                mock(SuspiciousAuthenticationService.class),
                Clock.fixed(NOW, ZoneOffset.UTC),
                eventPublisher);
        UserEntity user = new UserEntity();
        user.setId(userId);

        var result = service.beginRiskStepUp(user);

        assertEquals(HttpStatus.FORBIDDEN, result.status());
        assertNull(result.data());
        verify(eventPublisher).publishEvent(new MfaRecoveryRequiredEvent(userId));
    }

    @Test
    void emailOtpChallengeIsRejectedAtItsExpiryBoundaryWithoutConsumingAttempts() {
        UUID userId = UUID.randomUUID();
        UUID challengeId = UUID.randomUUID();
        MfaChallengeEntity challenge = emailOtpChallenge(userId, challengeId, NOW, 0);
        MfaChallengeRepository challengeRepository = mock(MfaChallengeRepository.class);
        when(challengeRepository.findByIdForUpdate(challengeId))
                .thenReturn(Optional.of(challenge));
        UserRepository userRepository = mock(UserRepository.class);
        MfaService service = service(
                emailOtpProperties(),
                challengeRepository,
                mock(UserMfaMethodRepository.class),
                userRepository,
                mock(SuspiciousAuthenticationService.class),
                Clock.fixed(NOW, ZoneOffset.UTC),
                mock(ApplicationEventPublisher.class));

        var result = service.verifyLoginOtp(challengeId, "12345678");

        assertEquals(HttpStatus.UNAUTHORIZED, result.status());
        assertEquals(0, challenge.getAttempts());
        assertNull(challenge.getConsumedAt());
        verify(userRepository, never()).findByIdForUpdate(userId);
    }

    @Test
    void emailOtpLoginIssuesChallengeAndConsumesItAfterSuccessfulVerification() {
        UUID userId = UUID.randomUUID();
        UserEntity user = new UserEntity();
        user.setId(userId);
        user.setIsActive(true);
        user.setEmailVerified(true);
        user.setPassword("current-password-hash");

        UserMfaMethodEntity enrolledMethod = new UserMfaMethodEntity();
        enrolledMethod.setMethod(MfaMethod.EMAIL_OTP);
        UserMfaMethodRepository methodRepository = mock(UserMfaMethodRepository.class);
        when(methodRepository.findAllByUserIdAndEnabledTrueOrderByCreatedAtAsc(userId))
                .thenReturn(List.of(enrolledMethod));

        MfaOtpDeliveryChannel otpChannel = mock(MfaOtpDeliveryChannel.class);
        when(otpChannel.method()).thenReturn(MfaMethod.EMAIL_OTP);
        when(otpChannel.isEnabled()).thenReturn(true);

        MfaChallengeRepository challengeRepository = mock(MfaChallengeRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        when(userRepository.findByIdForUpdate(userId)).thenReturn(Optional.of(user));
        MfaService service = service(
                emailOtpProperties(),
                challengeRepository,
                methodRepository,
                userRepository,
                mock(SuspiciousAuthenticationService.class),
                Clock.fixed(NOW, ZoneOffset.UTC),
                mock(ApplicationEventPublisher.class),
                List.of(otpChannel));

        var issued = service.beginLogin(user, MfaMethod.EMAIL_OTP);

        assertEquals(HttpStatus.ACCEPTED, issued.status());
        assertEquals("VERIFY", issued.data().action());
        ArgumentCaptor<MfaChallengeEntity> challengeCaptor =
                ArgumentCaptor.forClass(MfaChallengeEntity.class);
        verify(challengeRepository).save(challengeCaptor.capture());
        MfaChallengeEntity challenge = challengeCaptor.getValue();
        when(challengeRepository.findByIdForUpdate(challenge.getId()))
                .thenReturn(Optional.of(challenge));
        ArgumentCaptor<String> codeCaptor = ArgumentCaptor.forClass(String.class);
        verify(otpChannel).send(
                eq(user),
                codeCaptor.capture(),
                eq(Duration.ofMinutes(5)),
                eq(MfaChallengePurpose.LOGIN));

        var verified = service.verifyLoginOtp(
                issued.data().challengeId(), codeCaptor.getValue());

        assertEquals(HttpStatus.OK, verified.status());
        assertEquals(new MfaLoginCompletion(userId, MfaMethod.EMAIL_OTP), verified.data());
        assertEquals(NOW, challenge.getConsumedAt());
        assertEquals(0, challenge.getAttempts());
    }

    @Test
    void emailOtpEnrollmentVerifiesCodeEnablesMethodAndRevokesSessions() {
        UUID userId = UUID.randomUUID();
        UserEntity user = new UserEntity();
        user.setId(userId);
        user.setIsActive(true);
        user.setEmailVerified(true);
        user.setPassword("current-password-hash");

        UserRepository userRepository = mock(UserRepository.class);
        when(userRepository.findByIdForUpdate(userId)).thenReturn(Optional.of(user));
        UserMfaMethodRepository methodRepository = mock(UserMfaMethodRepository.class);
        List<UserMfaMethodEntity> activeMethods = new ArrayList<>();
        when(methodRepository.findAllByUserIdAndEnabledTrueOrderByCreatedAtAsc(userId))
                .thenAnswer(invocation -> List.copyOf(activeMethods));
        when(methodRepository.findByUserIdAndMethodAndEnabledTrue(
                userId, MfaMethod.EMAIL_OTP)).thenReturn(Optional.empty());
        when(methodRepository.findByUserIdAndMethod(userId, MfaMethod.EMAIL_OTP))
                .thenReturn(Optional.empty());
        doAnswer(invocation -> {
            UserMfaMethodEntity saved = invocation.getArgument(0);
            activeMethods.add(saved);
            return saved;
        }).when(methodRepository).save(any(UserMfaMethodEntity.class));

        EmailNotificationService emailNotificationService =
                mock(EmailNotificationService.class);
        when(emailNotificationService.isEnabled()).thenReturn(true);
        PasswordHashService passwordHashService = mock(PasswordHashService.class);
        when(passwordHashService.matches("current-password", "current-password-hash"))
                .thenReturn(true);
        SessionRevocationService sessionRevocationService =
                mock(SessionRevocationService.class);
        MfaOtpDeliveryChannel otpChannel = mock(MfaOtpDeliveryChannel.class);
        when(otpChannel.method()).thenReturn(MfaMethod.EMAIL_OTP);
        when(otpChannel.isEnabled()).thenReturn(true);

        MfaChallengeRepository challengeRepository = mock(MfaChallengeRepository.class);
        MfaService service = service(
                emailOtpProperties(),
                challengeRepository,
                methodRepository,
                userRepository,
                mock(SuspiciousAuthenticationService.class),
                Clock.fixed(NOW, ZoneOffset.UTC),
                mock(ApplicationEventPublisher.class),
                List.of(otpChannel),
                sessionRevocationService,
                passwordHashService,
                emailNotificationService);

        var issued = service.beginEmailEnrollment(userId, "current-password");

        assertEquals(HttpStatus.ACCEPTED, issued.status());
        assertEquals("ENROLL", issued.data().action());
        ArgumentCaptor<MfaChallengeEntity> challengeCaptor =
                ArgumentCaptor.forClass(MfaChallengeEntity.class);
        verify(challengeRepository).save(challengeCaptor.capture());
        MfaChallengeEntity challenge = challengeCaptor.getValue();
        when(challengeRepository.findByIdForUpdate(challenge.getId()))
                .thenReturn(Optional.of(challenge));
        ArgumentCaptor<String> codeCaptor = ArgumentCaptor.forClass(String.class);
        verify(otpChannel).send(
                eq(user),
                codeCaptor.capture(),
                eq(Duration.ofMinutes(5)),
                eq(MfaChallengePurpose.EMAIL_ENROLLMENT));

        var verified = service.verifyEmailEnrollment(
                userId, issued.data().challengeId(), codeCaptor.getValue());

        assertEquals(HttpStatus.OK, verified.status());
        assertEquals("Email MFA enrolled successfully", verified.message());
        MfaStatusResponse status = verified.data();
        assertTrue(status.enabled());
        assertEquals(List.of(MfaMethod.EMAIL_OTP), status.enrolledMethods());
        assertEquals(MfaMethod.EMAIL_OTP, status.preferredMethod());
        assertEquals(NOW, challenge.getConsumedAt());
        assertEquals(0, challenge.getAttempts());
        assertTrue(activeMethods.getFirst().isEnabled());
        assertTrue(activeMethods.getFirst().isPreferred());
        verify(sessionRevocationService).revokeAllForUser(userId, NOW);
    }

    @Test
    void changingPreferredMfaMethodPromotesSelectionAndRevokesSessions() {
        UUID userId = UUID.randomUUID();
        UserEntity user = eligibleUser(userId);
        UserMfaMethodEntity preferredPasskey =
                enrolledMethod(userId, MfaMethod.WEBAUTHN, true);
        UserMfaMethodEntity emailOtp =
                enrolledMethod(userId, MfaMethod.EMAIL_OTP, false);
        UserMfaMethodRepository methodRepository = mock(UserMfaMethodRepository.class);
        when(methodRepository.findAllByUserIdAndEnabledTrueOrderByCreatedAtAsc(userId))
                .thenReturn(List.of(preferredPasskey, emailOtp));
        when(methodRepository.findByUserIdAndMethodAndEnabledTrue(
                userId, MfaMethod.EMAIL_OTP)).thenReturn(Optional.of(emailOtp));
        UserRepository userRepository = mock(UserRepository.class);
        when(userRepository.findByIdForUpdate(userId)).thenReturn(Optional.of(user));
        PasswordHashService passwordHashService = mock(PasswordHashService.class);
        when(passwordHashService.matches("current-password", user.getPassword()))
                .thenReturn(true);
        SessionRevocationService sessionRevocationService =
                mock(SessionRevocationService.class);
        SuspiciousAuthenticationService suspiciousAuthenticationService =
                mock(SuspiciousAuthenticationService.class);
        MfaService service = service(
                emailOtpAndWebAuthnProperties(),
                mock(MfaChallengeRepository.class),
                methodRepository,
                userRepository,
                suspiciousAuthenticationService,
                Clock.fixed(NOW, ZoneOffset.UTC),
                mock(ApplicationEventPublisher.class),
                List.of(),
                sessionRevocationService,
                passwordHashService,
                mock(EmailNotificationService.class));

        var result = service.setPreferredMethod(
                userId, MfaMethod.EMAIL_OTP, "current-password");

        assertEquals(HttpStatus.OK, result.status());
        assertEquals("Preferred MFA method updated", result.message());
        assertTrue(emailOtp.isPreferred());
        assertEquals(NOW, emailOtp.getUpdatedAt());
        assertFalse(preferredPasskey.isPreferred());
        assertEquals(NOW, preferredPasskey.getUpdatedAt());
        verify(methodRepository).flush();
        verify(suspiciousAuthenticationService)
                .securityChange(user, "the preferred MFA method was changed");
        verify(sessionRevocationService).revokeAllForUser(userId, NOW);
    }

    @Test
    void disablingPreferredMfaMethodDeletesItAndPromotesRemainingMethod() {
        UUID userId = UUID.randomUUID();
        UserEntity user = eligibleUser(userId);
        UserMfaMethodEntity emailOtp =
                enrolledMethod(userId, MfaMethod.EMAIL_OTP, true);
        UserMfaMethodEntity passkey =
                enrolledMethod(userId, MfaMethod.WEBAUTHN, false);
        List<UserMfaMethodEntity> activeMethods =
                new ArrayList<>(List.of(emailOtp, passkey));
        UserMfaMethodRepository methodRepository = mock(UserMfaMethodRepository.class);
        when(methodRepository.findAllByUserIdAndEnabledTrueOrderByCreatedAtAsc(userId))
                .thenAnswer(invocation -> List.copyOf(activeMethods));
        when(methodRepository.findByUserIdAndMethodAndEnabledTrue(
                userId, MfaMethod.EMAIL_OTP)).thenReturn(Optional.of(emailOtp));
        doAnswer(invocation -> {
            MfaMethod method = invocation.getArgument(1);
            activeMethods.removeIf(entry -> entry.getMethod() == method);
            return null;
        }).when(methodRepository).deleteByUserIdAndMethod(userId, MfaMethod.EMAIL_OTP);
        UserRepository userRepository = mock(UserRepository.class);
        when(userRepository.findByIdForUpdate(userId)).thenReturn(Optional.of(user));
        PasswordHashService passwordHashService = mock(PasswordHashService.class);
        when(passwordHashService.matches("current-password", user.getPassword()))
                .thenReturn(true);
        SessionRevocationService sessionRevocationService =
                mock(SessionRevocationService.class);
        SuspiciousAuthenticationService suspiciousAuthenticationService =
                mock(SuspiciousAuthenticationService.class);
        MfaService service = service(
                emailOtpAndWebAuthnProperties(),
                mock(MfaChallengeRepository.class),
                methodRepository,
                userRepository,
                suspiciousAuthenticationService,
                Clock.fixed(NOW, ZoneOffset.UTC),
                mock(ApplicationEventPublisher.class),
                List.of(),
                sessionRevocationService,
                passwordHashService,
                mock(EmailNotificationService.class));

        var result = service.disableMethod(
                userId, MfaMethod.EMAIL_OTP, "current-password");

        assertEquals(HttpStatus.OK, result.status());
        assertEquals("MFA method disabled successfully", result.message());
        assertFalse(emailOtp.isPreferred());
        assertTrue(passkey.isPreferred());
        assertEquals(NOW, passkey.getUpdatedAt());
        verify(methodRepository).deleteByUserIdAndMethod(userId, MfaMethod.EMAIL_OTP);
        verify(suspiciousAuthenticationService)
                .securityChange(user, "an MFA method was disabled");
        verify(sessionRevocationService).revokeAllForUser(userId, NOW);
    }

    @Test
    void emailOtpChallengeIsConsumedAtMaximumFailedAttempts() {
        UUID userId = UUID.randomUUID();
        UUID challengeId = UUID.randomUUID();
        MfaChallengeEntity challenge = emailOtpChallenge(
                userId, challengeId, NOW.plus(Duration.ofMinutes(5)), 0);
        MfaChallengeRepository challengeRepository = mock(MfaChallengeRepository.class);
        when(challengeRepository.findByIdForUpdate(challengeId))
                .thenReturn(Optional.of(challenge));
        SuspiciousAuthenticationService suspiciousAuthenticationService =
                mock(SuspiciousAuthenticationService.class);
        MfaService service = service(
                emailOtpProperties(),
                challengeRepository,
                mock(UserMfaMethodRepository.class),
                mock(UserRepository.class),
                suspiciousAuthenticationService,
                Clock.fixed(NOW, ZoneOffset.UTC),
                mock(ApplicationEventPublisher.class));

        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            var result = service.verifyLoginOtp(challengeId, "incorrect");

            assertEquals(HttpStatus.UNAUTHORIZED, result.status());
            assertEquals(attempt, challenge.getAttempts());
            if (attempt < MAX_ATTEMPTS) {
                assertNull(challenge.getConsumedAt());
            } else {
                assertEquals(NOW, challenge.getConsumedAt());
            }
        }

        var lockedResult = service.verifyLoginOtp(challengeId, "incorrect");

        assertEquals(HttpStatus.UNAUTHORIZED, lockedResult.status());
        assertEquals(MAX_ATTEMPTS, challenge.getAttempts());
        assertEquals(NOW, challenge.getConsumedAt());
        verify(suspiciousAuthenticationService, times(MAX_ATTEMPTS))
                .recordFailedMfa(userId);
    }

    @Test
    void expiredPasskeyLoginChallengeIsRejectedWithoutInvokingVerifierOrConsumingAttempts()
            throws Exception {
        UUID userId = UUID.randomUUID();
        UUID challengeId = UUID.randomUUID();
        MfaChallengeEntity challenge = passkeyChallenge(
                userId, challengeId, NOW, 0, "current-password-hash");
        MfaChallengeRepository challengeRepository = mock(MfaChallengeRepository.class);
        when(challengeRepository.findByIdForUpdate(challengeId))
                .thenReturn(Optional.of(challenge));
        UserRepository userRepository = mock(UserRepository.class);
        WebAuthnRelyingPartyOperations webAuthnOperations =
                mock(WebAuthnRelyingPartyOperations.class);
        MfaService service = passkeyService(
                challengeRepository,
                userRepository,
                mock(SuspiciousAuthenticationService.class),
                webAuthnOperations,
                passkeyObjectMapper());

        var result = service.verifyLoginPasskey(challengeId, new ObjectMapper().readTree("{}"));

        assertEquals(HttpStatus.UNAUTHORIZED, result.status());
        assertEquals(0, challenge.getAttempts());
        assertNull(challenge.getConsumedAt());
        verify(userRepository, never()).findByIdForUpdate(userId);
        verify(webAuthnOperations, never())
                .authenticate(any(RelyingPartyAuthenticationRequest.class));
    }

    @Test
    void rejectedPasskeyAssertionIncrementsAttemptsAndRecordsMfaFailure() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID challengeId = UUID.randomUUID();
        MfaChallengeEntity challenge = passkeyChallenge(
                userId, challengeId, NOW.plus(Duration.ofMinutes(5)), 0, "current-password-hash");
        MfaChallengeRepository challengeRepository = mock(MfaChallengeRepository.class);
        when(challengeRepository.findByIdForUpdate(challengeId))
                .thenReturn(Optional.of(challenge));
        UserRepository userRepository = mock(UserRepository.class);
        when(userRepository.findByIdForUpdate(userId))
                .thenReturn(Optional.of(eligibleUser(userId)));
        SuspiciousAuthenticationService suspiciousAuthenticationService =
                mock(SuspiciousAuthenticationService.class);
        WebAuthnRelyingPartyOperations webAuthnOperations =
                mock(WebAuthnRelyingPartyOperations.class);
        when(webAuthnOperations.authenticate(any(RelyingPartyAuthenticationRequest.class)))
                .thenThrow(new WebAuthnException("invalid assertion"));
        ObjectMapper objectMapper = passkeyObjectMapper();
        MfaService service = passkeyService(
                challengeRepository,
                userRepository,
                suspiciousAuthenticationService,
                webAuthnOperations,
                objectMapper);

        var result = service.verifyLoginPasskey(
                challengeId, passkeyAssertionJson(objectMapper));

        assertEquals(HttpStatus.UNAUTHORIZED, result.status());
        assertEquals(1, challenge.getAttempts());
        assertNull(challenge.getConsumedAt());
        verify(webAuthnOperations).authenticate(any(RelyingPartyAuthenticationRequest.class));
        verify(suspiciousAuthenticationService).recordFailedMfa(userId);
    }

    @Test
    void passkeyChallengeIsConsumedAtMaximumFailedAttemptsAndReplayHasNoFurtherEffects()
            throws Exception {
        UUID userId = UUID.randomUUID();
        UUID challengeId = UUID.randomUUID();
        MfaChallengeEntity challenge = passkeyChallenge(
                userId,
                challengeId,
                NOW.plus(Duration.ofMinutes(5)),
                MAX_ATTEMPTS - 1,
                "current-password-hash");
        MfaChallengeRepository challengeRepository = mock(MfaChallengeRepository.class);
        when(challengeRepository.findByIdForUpdate(challengeId))
                .thenReturn(Optional.of(challenge));
        UserRepository userRepository = mock(UserRepository.class);
        when(userRepository.findByIdForUpdate(userId))
                .thenReturn(Optional.of(eligibleUser(userId)));
        SuspiciousAuthenticationService suspiciousAuthenticationService =
                mock(SuspiciousAuthenticationService.class);
        WebAuthnRelyingPartyOperations webAuthnOperations =
                mock(WebAuthnRelyingPartyOperations.class);
        when(webAuthnOperations.authenticate(any(RelyingPartyAuthenticationRequest.class)))
                .thenThrow(new WebAuthnException("invalid assertion"));
        ObjectMapper objectMapper = passkeyObjectMapper();
        MfaService service = passkeyService(
                challengeRepository,
                userRepository,
                suspiciousAuthenticationService,
                webAuthnOperations,
                objectMapper);
        JsonNode credential = passkeyAssertionJson(objectMapper);

        var firstResult = service.verifyLoginPasskey(challengeId, credential);
        var replayResult = service.verifyLoginPasskey(challengeId, credential);

        assertEquals(HttpStatus.UNAUTHORIZED, firstResult.status());
        assertEquals(HttpStatus.UNAUTHORIZED, replayResult.status());
        assertEquals(MAX_ATTEMPTS, challenge.getAttempts());
        assertEquals(NOW, challenge.getConsumedAt());
        verify(webAuthnOperations).authenticate(any(RelyingPartyAuthenticationRequest.class));
        verify(suspiciousAuthenticationService).recordFailedMfa(userId);
    }

    private static MfaChallengeEntity passkeyChallenge(
            UUID userId,
            UUID challengeId,
            Instant expiresAt,
            int attempts,
            String passwordHash) {
        MfaChallengeEntity challenge = new MfaChallengeEntity();
        challenge.setId(challengeId);
        challenge.setUserId(userId);
        challenge.setPurpose(MfaChallengePurpose.LOGIN);
        challenge.setMethod(MfaMethod.WEBAUTHN);
        challenge.setPasswordHashDigest(passwordHashDigest(passwordHash));
        challenge.setOptionsJson("""
                {
                  "challenge": "Y2hhbGxlbmdl",
                  "rpId": "localhost",
                  "allowCredentials": []
                }
                """);
        challenge.setAttempts(attempts);
        challenge.setExpiresAt(expiresAt);
        return challenge;
    }

    private static String passwordHashDigest(String passwordHash) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(passwordHash.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    private static ObjectMapper passkeyObjectMapper() {
        return JsonMapper.builder().addModule(new WebauthnJacksonModule()).build();
    }

    private static JsonNode passkeyAssertionJson(ObjectMapper objectMapper) throws Exception {
        return objectMapper.readTree("""
                {
                  "id": "Y3JlZGVudGlhbA",
                  "type": "public-key",
                  "rawId": "Y3JlZGVudGlhbA",
                  "response": {
                    "clientDataJSON": "Y2xpZW50",
                    "authenticatorData": "YXV0aA",
                    "signature": "c2ln"
                  }
                }
                """);
    }

    private static MfaService passkeyService(
            MfaChallengeRepository challengeRepository,
            UserRepository userRepository,
            SuspiciousAuthenticationService suspiciousAuthenticationService,
            WebAuthnRelyingPartyOperations webAuthnOperations,
            ObjectMapper objectMapper) {
        return service(
                emailOtpAndWebAuthnProperties(),
                challengeRepository,
                mock(UserMfaMethodRepository.class),
                userRepository,
                suspiciousAuthenticationService,
                Clock.fixed(NOW, ZoneOffset.UTC),
                mock(ApplicationEventPublisher.class),
                List.of(),
                mock(SessionRevocationService.class),
                mock(PasswordHashService.class),
                mock(EmailNotificationService.class),
                webAuthnOperations,
                objectMapper);
    }

    private static MfaChallengeEntity emailOtpChallenge(
            UUID userId, UUID challengeId, Instant expiresAt, int attempts) {
        MfaChallengeEntity challenge = new MfaChallengeEntity();
        challenge.setId(challengeId);
        challenge.setUserId(userId);
        challenge.setPurpose(MfaChallengePurpose.LOGIN);
        challenge.setMethod(MfaMethod.EMAIL_OTP);
        challenge.setAttempts(attempts);
        challenge.setExpiresAt(expiresAt);
        return challenge;
    }

    private static UserEntity eligibleUser(UUID userId) {
        UserEntity user = new UserEntity();
        user.setId(userId);
        user.setIsActive(true);
        user.setEmailVerified(true);
        user.setPassword("current-password-hash");
        return user;
    }

    private static UserMfaMethodEntity enrolledMethod(
            UUID userId, MfaMethod method, boolean preferred) {
        UserMfaMethodEntity entry = new UserMfaMethodEntity();
        entry.setId(UUID.randomUUID());
        entry.setUserId(userId);
        entry.setMethod(method);
        entry.setEnabled(true);
        entry.setPreferred(preferred);
        entry.setCreatedAt(NOW.minusSeconds(1));
        entry.setUpdatedAt(NOW.minusSeconds(1));
        return entry;
    }

    private static MfaProperties emailOtpProperties() {
        return new MfaProperties(
                true,
                true,
                MfaProfile.STANDARD,
                MfaMethod.EMAIL_OTP,
                Set.of(MfaMethod.EMAIL_OTP),
                Duration.ofMinutes(5),
                MAX_ATTEMPTS,
                "auth.example.com",
                Set.of("https://app.example.com"));
    }

    private static MfaProperties emailOtpAndWebAuthnProperties() {
        return new MfaProperties(
                true,
                false,
                MfaProfile.STANDARD,
                MfaMethod.EMAIL_OTP,
                Set.of(MfaMethod.EMAIL_OTP, MfaMethod.WEBAUTHN),
                Duration.ofMinutes(5),
                MAX_ATTEMPTS,
                "auth.example.com",
                Set.of("https://app.example.com"));
    }

    private static MfaService service(
            MfaProperties properties,
            MfaChallengeRepository challengeRepository,
            UserMfaMethodRepository methodRepository,
            UserRepository userRepository,
            SuspiciousAuthenticationService suspiciousAuthenticationService,
            Clock clock,
            ApplicationEventPublisher eventPublisher) {
        return service(
                properties,
                challengeRepository,
                methodRepository,
                userRepository,
                suspiciousAuthenticationService,
                clock,
                eventPublisher,
                List.of());
    }

    private static MfaService service(
            MfaProperties properties,
            MfaChallengeRepository challengeRepository,
            UserMfaMethodRepository methodRepository,
            UserRepository userRepository,
            SuspiciousAuthenticationService suspiciousAuthenticationService,
            Clock clock,
            ApplicationEventPublisher eventPublisher,
            List<MfaOtpDeliveryChannel> otpChannels) {
        return service(
                properties,
                challengeRepository,
                methodRepository,
                userRepository,
                suspiciousAuthenticationService,
                clock,
                eventPublisher,
                otpChannels,
                mock(SessionRevocationService.class),
                mock(PasswordHashService.class),
                mock(EmailNotificationService.class));
    }

    private static MfaService service(
            MfaProperties properties,
            MfaChallengeRepository challengeRepository,
            UserMfaMethodRepository methodRepository,
            UserRepository userRepository,
            SuspiciousAuthenticationService suspiciousAuthenticationService,
            Clock clock,
            ApplicationEventPublisher eventPublisher,
            List<MfaOtpDeliveryChannel> otpChannels,
            SessionRevocationService sessionRevocationService,
            PasswordHashService passwordHashService,
            EmailNotificationService emailNotificationService) {
        return service(
                properties,
                challengeRepository,
                methodRepository,
                userRepository,
                suspiciousAuthenticationService,
                clock,
                eventPublisher,
                otpChannels,
                sessionRevocationService,
                passwordHashService,
                emailNotificationService,
                mock(WebAuthnRelyingPartyOperations.class),
                mock(ObjectMapper.class));
    }

    private static MfaService service(
            MfaProperties properties,
            MfaChallengeRepository challengeRepository,
            UserMfaMethodRepository methodRepository,
            UserRepository userRepository,
            SuspiciousAuthenticationService suspiciousAuthenticationService,
            Clock clock,
            ApplicationEventPublisher eventPublisher,
            List<MfaOtpDeliveryChannel> otpChannels,
            SessionRevocationService sessionRevocationService,
            PasswordHashService passwordHashService,
            EmailNotificationService emailNotificationService,
            WebAuthnRelyingPartyOperations webAuthnOperations,
            ObjectMapper webAuthnObjectMapper) {
        JwtProperties jwtProperties = mock(JwtProperties.class);
        when(jwtProperties.secretKey()).thenReturn(new SecretKeySpec(
                "unit-test-mfa-hmac-key".getBytes(StandardCharsets.UTF_8),
                "HmacSHA256"));
        return new MfaService(
                properties,
                challengeRepository,
                methodRepository,
                userRepository,
                sessionRevocationService,
                passwordHashService,
                emailNotificationService,
                otpChannels,
                mock(PublicKeyCredentialUserEntityRepository.class),
                mock(UserCredentialRepository.class),
                webAuthnOperations,
                webAuthnObjectMapper,
                jwtProperties,
                suspiciousAuthenticationService,
                clock,
                eventPublisher);
    }
}
