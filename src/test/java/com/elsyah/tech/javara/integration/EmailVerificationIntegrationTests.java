package com.elsyah.tech.javara.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import com.elsyah.tech.javara.entity.auth.AdminMfaRecoveryAuditEntity;
import com.elsyah.tech.javara.entity.auth.EmailVerificationTokenEntity;
import com.elsyah.tech.javara.entity.auth.MfaMethod;
import com.elsyah.tech.javara.entity.auth.PasswordResetTokenEntity;
import com.elsyah.tech.javara.entity.auth.UserMfaMethodEntity;
import com.elsyah.tech.javara.entity.user.UserEntity;
import com.elsyah.tech.javara.entity.user.UserRole;
import com.elsyah.tech.javara.middleware.security.MfaProperties;
import com.elsyah.tech.javara.repository.auth.AdminMfaRecoveryAuditRepository;
import com.elsyah.tech.javara.repository.auth.AdminPasswordResetAuditRepository;
import com.elsyah.tech.javara.repository.auth.EmailVerificationTokenRepository;
import com.elsyah.tech.javara.repository.auth.MfaChallengeRepository;
import com.elsyah.tech.javara.repository.auth.MfaRecoveryTokenRepository;
import com.elsyah.tech.javara.repository.auth.PasswordResetTokenRepository;
import com.elsyah.tech.javara.repository.auth.RefreshTokenRepository;
import com.elsyah.tech.javara.repository.auth.UserMfaMethodRepository;
import org.springframework.security.web.webauthn.api.Bytes;
import org.springframework.security.web.webauthn.management.PublicKeyCredentialUserEntityRepository;
import com.elsyah.tech.javara.repository.user.UserRepository;
import com.elsyah.tech.javara.service.auth.AuthService;
import com.elsyah.tech.javara.service.auth.AuthServiceResult;
import com.elsyah.tech.javara.service.auth.MfaService;
import com.elsyah.tech.javara.service.email.EmailDelivery;
import com.elsyah.tech.javara.service.email.EmailEventType;
import com.elsyah.tech.javara.service.email.EmailMessageEvent;
import com.elsyah.tech.javara.service.user.UserService;
import com.elsyah.tech.javara.service.user.UserRoleService;
import com.elsyah.tech.javara.testsupport.PostgresRedisTestSupport;
import com.elsyah.tech.javara.utils.security.PasswordHashService;
import com.elsyah.tech.javara.request.auth.LoginRequest;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(properties = {
        "app.name=Integration Portal",
        "app.branding.powered-by=JAVARA",
        "app.security.jwt.signing-key=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "app.security.jwt.transport=BEARER",
        "app.security.mfa.recovery-mode=BOTH",
        "app.security.bootstrap-admin.enabled=false",
        "app.middleware.rate-limit.login.max-requests=1000",
        "app.middleware.rate-limit.register.max-requests=100",
        "app.middleware.rate-limit.session-reauth.max-requests=100",
        "app.email.enabled=true",
        "app.email.from-address=notifications@example.com",
        "app.email.public-base-url=http://localhost:8080",
        "spring.mail.host=localhost",
        "spring.mail.username=test@example.com",
        "spring.mail.password=test-only",
        "spring.mail.properties.mail.smtp.auth=true",
        "spring.mail.properties.mail.smtp.starttls.enable=true"
})
@AutoConfigureMockMvc
@Import(EmailVerificationIntegrationTests.TestMailConfiguration.class)
class EmailVerificationIntegrationTests extends PostgresRedisTestSupport {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private EmailVerificationTokenRepository verificationTokenRepository;

    @Autowired
    private PasswordResetTokenRepository passwordResetTokenRepository;

    @Autowired
    private AdminPasswordResetAuditRepository passwordResetAuditRepository;

    @Autowired
    private MfaChallengeRepository mfaChallengeRepository;

    @Autowired
    private MfaRecoveryTokenRepository mfaRecoveryTokenRepository;

    @Autowired
    private AdminMfaRecoveryAuditRepository mfaRecoveryAuditRepository;

    @Autowired
    @Qualifier("mfaWebAuthnObjectMapper")
    private ObjectMapper webAuthnObjectMapper;

    @Autowired
    private UserMfaMethodRepository userMfaMethodRepository;

    @Autowired
    private PublicKeyCredentialUserEntityRepository webAuthnUserRepository;

    @Autowired
    private PasswordHashService passwordHashService;

    @Autowired
    private AuthService authService;

    @Autowired
    private MfaService mfaService;

    @Autowired
    private MfaProperties mfaProperties;

    @Autowired
    private JwtDecoder jwtDecoder;

    @Autowired
    private UserService userService;

    @Autowired
    private UserRoleService userRoleService;

    @Autowired
    private RecordingEmailDelivery emailDelivery;

    private final List<UUID> createdUserIds = new ArrayList<>();

    @AfterEach
    void cleanUpUsers() {
        mfaRecoveryAuditRepository.deleteAll(mfaRecoveryAuditRepository.findAll().stream()
                .filter(audit -> createdUserIds.contains(audit.getActorUserId())
                        || createdUserIds.contains(audit.getTargetUserId()))
                .toList());
        for (UUID userId : createdUserIds) {
            passwordResetAuditRepository.deleteByActorUserId(userId);
            passwordResetAuditRepository.deleteByTargetUserId(userId);
            mfaChallengeRepository.deleteByUserId(userId);
            mfaRecoveryTokenRepository.deleteByUserId(userId);
            userMfaMethodRepository.deleteByUserId(userId);
            webAuthnUserRepository.delete(webAuthnUserId(userId));
            passwordResetTokenRepository.deleteByUserId(userId);
            verificationTokenRepository.deleteByUserId(userId);
            refreshTokenRepository.deleteByUserId(userId);
            userRepository.deleteById(userId);
        }

        createdUserIds.clear();
        emailDelivery.clear();
    }

    @Test
    void emailMfaRequiresVerificationBeforeIssuingTokensAndConsumesChallenge()
            throws Exception {
        UserEntity target = createVerifiedUser("target-current-password-123");
        enableEmailOtpForLogin(target);

        AuthServiceResult pending = authService.login(
                new LoginRequest(target.getEmail(), "target-current-password-123"));

        assertEquals(HttpStatus.ACCEPTED, pending.status());
        assertNull(pending.accessToken());
        assertNull(pending.refreshToken());
        assertNotNull(pending.mfaChallenge());
        EmailMessageEvent codeEmail = emailDelivery.last(EmailEventType.MFA_ONE_TIME_CODE);
        assertEquals(
                "Your Integration Portal sign-in verification code", codeEmail.subject());
        assertTrue(codeEmail.body().contains("complete sign-in"));
        assertFalse(codeEmail.body().contains("MFA setup"));
        String marker = "complete sign-in to your Integration Portal account: ";
        int codeStart = codeEmail.body().indexOf(marker) + marker.length();
        String code = codeEmail.body().substring(codeStart, codeStart + 8);
        assertTrue(code.matches("[0-9]{8}"));

        String incorrectCode = "00000000".equals(code) ? "00000001" : "00000000";
        mockMvc.perform(post("/api/v1/auth/mfa/login/otp/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"challengeId":"%s","code":"%s"}
                                """.formatted(UUID.randomUUID(), code)))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/auth/mfa/login/otp/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"challengeId":"%s","code":"%s"}
                                """.formatted(
                                        pending.mfaChallenge().challengeId(), incorrectCode)))
                .andExpect(status().isUnauthorized())
                .andExpect(content().string(containsString(
                        "MFA challenge is invalid, expired, or has already been used")));

        String authenticatedResponse = mockMvc.perform(
                        post("/api/v1/auth/mfa/login/otp/verify")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {"challengeId":"%s","code":"%s"}
                                        """.formatted(
                                                pending.mfaChallenge().challengeId(), code)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.refreshToken").isNotEmpty())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String accessToken = webAuthnObjectMapper.readTree(authenticatedResponse)
                .path("data")
                .path("accessToken")
                .asText();
        assertEquals(
                List.of("pwd", "otp"),
                jwtDecoder.decode(accessToken).getClaimAsStringList("amr"));
        assertEquals(
                "pwd,otp",
                refreshTokenRepository.findByUserIdAndRevokedAtIsNull(target.getId())
                        .getFirst()
                        .getAuthenticationMethods());
        mockMvc.perform(post("/api/v1/auth/mfa/login/otp/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"challengeId":"%s","code":"%s"}
                                """.formatted(
                                        pending.mfaChallenge().challengeId(), code)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void expiredEmailMfaChallengeIsRejectedWithoutIncrementingAttempts() throws Exception {
        UserEntity target = createVerifiedUser("target-current-password-123");
        enableEmailOtpForLogin(target);
        AuthServiceResult pending = authService.login(
                new LoginRequest(target.getEmail(), "target-current-password-123"));
        UUID challengeId = pending.mfaChallenge().challengeId();
        var challenge = mfaChallengeRepository.findById(challengeId).orElseThrow();
        challenge.setExpiresAt(java.time.Instant.now().minusSeconds(1));
        mfaChallengeRepository.saveAndFlush(challenge);

        mockMvc.perform(post("/api/v1/auth/mfa/login/otp/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"challengeId":"%s","code":"12345678"}
                                """.formatted(challengeId)))
                .andExpect(status().isUnauthorized());

        var rejectedChallenge = mfaChallengeRepository.findById(challengeId).orElseThrow();
        assertEquals(0, rejectedChallenge.getAttempts());
        assertNull(rejectedChallenge.getConsumedAt());
    }

    @Test
    void emailMfaChallengeIsConsumedAfterMaximumFailedAttempts() throws Exception {
        UserEntity target = createVerifiedUser("target-current-password-123");
        enableEmailOtpForLogin(target);
        AuthServiceResult pending = authService.login(
                new LoginRequest(target.getEmail(), "target-current-password-123"));
        UUID challengeId = pending.mfaChallenge().challengeId();
        EmailMessageEvent codeEmail = emailDelivery.last(EmailEventType.MFA_ONE_TIME_CODE);
        String marker = "complete sign-in to your Integration Portal account: ";
        int codeStart = codeEmail.body().indexOf(marker) + marker.length();
        String code = codeEmail.body().substring(codeStart, codeStart + 8);
        String incorrectCode = "00000000".equals(code) ? "00000001" : "00000000";
        String remoteAddress = UUID.randomUUID().toString();

        for (int attempt = 1; attempt <= mfaProperties.maxAttempts(); attempt++) {
            mockMvc.perform(post("/api/v1/auth/mfa/login/otp/verify")
                            .with(request -> {
                                request.setRemoteAddr(remoteAddress);
                                return request;
                            })
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"challengeId":"%s","code":"%s"}
                                    """.formatted(challengeId, incorrectCode)))
                    .andExpect(status().isUnauthorized());
            assertEquals(
                    attempt,
                    mfaChallengeRepository.findById(challengeId).orElseThrow().getAttempts());
        }

        var lockedChallenge = mfaChallengeRepository.findById(challengeId).orElseThrow();
        assertNotNull(lockedChallenge.getConsumedAt());
        mockMvc.perform(post("/api/v1/auth/mfa/login/otp/verify")
                        .with(request -> {
                            request.setRemoteAddr(remoteAddress);
                            return request;
                        })
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"challengeId":"%s","code":"%s"}
                                """.formatted(challengeId, code)))
                .andExpect(status().isUnauthorized());
        assertEquals(
                mfaProperties.maxAttempts(),
                mfaChallengeRepository.findById(challengeId).orElseThrow().getAttempts());
    }

    @Test
    void emailMfaEnrollmentSendsAnEmailSpecificToSetupPurpose() throws Exception {
        UserEntity target = createVerifiedUser("target-current-password-123");
        AuthServiceResult login = authService.login(
                new LoginRequest(target.getEmail(), "target-current-password-123"));

        mockMvc.perform(post("/api/v1/auth/mfa/email/enroll")
                        .header("Authorization", "Bearer " + login.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword":"target-current-password-123"}
                                """))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.data.action").value("ENROLL"));

        EmailMessageEvent codeEmail = emailDelivery.last(EmailEventType.MFA_ONE_TIME_CODE);
        assertEquals("Your Integration Portal MFA enrollment code", codeEmail.subject());
        assertTrue(codeEmail.body().contains("enroll email OTP MFA"));
        assertTrue(codeEmail.body().contains(
                "This code is only for MFA setup and cannot be used to sign in."));
        assertFalse(codeEmail.body().contains("complete sign-in"));
    }

    @Test
    void emailMfaEnrollmentRejectsWrongCodeThenEnablesMethodAndRevokesSession()
            throws Exception {
        UserEntity target = createVerifiedUser("target-current-password-123");
        AuthServiceResult login = authService.login(
                new LoginRequest(target.getEmail(), "target-current-password-123"));
        assertEquals(HttpStatus.OK, login.status());
        assertEquals(
                1,
                refreshTokenRepository.findByUserIdAndRevokedAtIsNull(target.getId()).size());

        String enrollmentResponse = mockMvc.perform(post("/api/v1/auth/mfa/email/enroll")
                        .header("Authorization", "Bearer " + login.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword":"target-current-password-123"}
                                """))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.data.action").value("ENROLL"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        UUID challengeId = UUID.fromString(webAuthnObjectMapper.readTree(enrollmentResponse)
                .path("data")
                .path("challengeId")
                .asText());
        EmailMessageEvent codeEmail = emailDelivery.last(EmailEventType.MFA_ONE_TIME_CODE);
        String marker = "Use this one-time code to enroll email OTP MFA for your "
                + "Integration Portal account: ";
        int codeStart = codeEmail.body().indexOf(marker) + marker.length();
        String code = codeEmail.body().substring(codeStart, codeStart + 8);
        assertTrue(code.matches("[0-9]{8}"));
        String incorrectCode = "00000000".equals(code) ? "00000001" : "00000000";

        mockMvc.perform(post("/api/v1/auth/mfa/email/enroll/verify")
                        .header("Authorization", "Bearer " + login.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"challengeId":"%s","code":"%s"}
                                """.formatted(challengeId, incorrectCode)))
                .andExpect(status().isUnauthorized());
        var pendingChallenge = mfaChallengeRepository.findById(challengeId).orElseThrow();
        assertEquals(1, pendingChallenge.getAttempts());
        assertNull(pendingChallenge.getConsumedAt());

        mockMvc.perform(post("/api/v1/auth/mfa/email/enroll/verify")
                        .header("Authorization", "Bearer " + login.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"challengeId":"%s","code":"%s"}
                                """.formatted(challengeId, code)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Email MFA enrolled successfully"))
                .andExpect(jsonPath("$.data.enabled").value(true))
                .andExpect(jsonPath("$.data.enrolledMethods[0]").value("EMAIL_OTP"))
                .andExpect(jsonPath("$.data.preferredMethod").value("EMAIL_OTP"));

        var completedChallenge = mfaChallengeRepository.findById(challengeId).orElseThrow();
        assertNotNull(completedChallenge.getConsumedAt());
        UserMfaMethodEntity enrolledMethod = userMfaMethodRepository
                .findByUserIdAndMethod(target.getId(), MfaMethod.EMAIL_OTP)
                .orElseThrow();
        assertTrue(enrolledMethod.isEnabled());
        assertTrue(enrolledMethod.isPreferred());
        assertTrue(refreshTokenRepository
                .findByUserIdAndRevokedAtIsNull(target.getId()).isEmpty());
        mockMvc.perform(get("/api/v1/auth/sessions")
                        .header("Authorization", "Bearer " + login.accessToken()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void mfaPreferenceAndDisableRoutesUpdateMethodsAndRevokeSessions() throws Exception {
        UserEntity target = createVerifiedUser("target-current-password-123");
        enableEmailOtpForLogin(target);
        AuthServiceResult authenticated = loginWithEmailOtp(target);

        mockMvc.perform(post("/api/v1/auth/mfa/preference")
                        .header("Authorization", "Bearer " + authenticated.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "method":"EMAIL_OTP",
                                  "currentPassword":"target-current-password-123"
                                }
                                """))
                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.message").value("Preferred MFA method updated"))
                .andExpect(jsonPath("$.data.enabled").value(true))
                .andExpect(jsonPath("$.data.preferredMethod").value("EMAIL_OTP"));
        assertTrue(userMfaMethodRepository
                .findByUserIdAndMethod(target.getId(), MfaMethod.EMAIL_OTP)
                .orElseThrow()
                .isPreferred());
        mockMvc.perform(get("/api/v1/auth/sessions")
                        .header("Authorization", "Bearer " + authenticated.accessToken()))
                .andExpect(status().isUnauthorized());

        AuthServiceResult reauthenticated = loginWithEmailOtp(target);
        mockMvc.perform(post("/api/v1/auth/mfa/disable")
                        .header("Authorization", "Bearer " + reauthenticated.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "method":"EMAIL_OTP",
                                  "currentPassword":"target-current-password-123"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("MFA method disabled successfully"))
                .andExpect(jsonPath("$.data.enabled").value(false));
        assertTrue(userMfaMethodRepository
                .findByUserIdAndMethod(target.getId(), MfaMethod.EMAIL_OTP)
                .isEmpty());
        assertTrue(refreshTokenRepository
                .findByUserIdAndRevokedAtIsNull(target.getId()).isEmpty());
        mockMvc.perform(get("/api/v1/auth/sessions")
                        .header("Authorization", "Bearer " + reauthenticated.accessToken()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void disablingPreferredMfaPromotesTheRemainingMethodWithoutViolatingUniqueness() {
        UserEntity target = createVerifiedUser("target-current-password-123");
        java.time.Instant now = java.time.Instant.now();

        UserMfaMethodEntity preferredEmail = new UserMfaMethodEntity();
        preferredEmail.setId(UUID.randomUUID());
        preferredEmail.setUserId(target.getId());
        preferredEmail.setMethod(MfaMethod.EMAIL_OTP);
        preferredEmail.setEnabled(true);
        preferredEmail.setPreferred(true);
        preferredEmail.setCreatedAt(now);
        preferredEmail.setUpdatedAt(now);
        userMfaMethodRepository.saveAndFlush(preferredEmail);

        UserMfaMethodEntity passkey = new UserMfaMethodEntity();
        passkey.setId(UUID.randomUUID());
        passkey.setUserId(target.getId());
        passkey.setMethod(MfaMethod.WEBAUTHN);
        passkey.setEnabled(true);
        passkey.setPreferred(false);
        passkey.setCreatedAt(now.plusSeconds(1));
        passkey.setUpdatedAt(now.plusSeconds(1));
        userMfaMethodRepository.saveAndFlush(passkey);

        var result = mfaService.disableMethod(
                target.getId(), MfaMethod.EMAIL_OTP, "target-current-password-123");

        assertEquals(HttpStatus.OK, result.status());
        UserMfaMethodEntity remaining =
                userMfaMethodRepository.findByUserIdAndMethod(
                        target.getId(), MfaMethod.WEBAUTHN).orElseThrow();
        assertTrue(remaining.isEnabled());
        assertTrue(remaining.isPreferred());
    }

    @Test
    void changingPreferredMfaPromotesSelectedMethodWithoutViolatingUniqueness() {
        UserEntity target = createVerifiedUser("target-current-password-123");
        java.time.Instant now = java.time.Instant.now();

        UserMfaMethodEntity email = new UserMfaMethodEntity();
        email.setId(UUID.randomUUID());
        email.setUserId(target.getId());
        email.setMethod(MfaMethod.EMAIL_OTP);
        email.setEnabled(true);
        email.setPreferred(false);
        email.setCreatedAt(now);
        email.setUpdatedAt(now);
        userMfaMethodRepository.saveAndFlush(email);

        UserMfaMethodEntity passkey = new UserMfaMethodEntity();
        passkey.setId(UUID.randomUUID());
        passkey.setUserId(target.getId());
        passkey.setMethod(MfaMethod.WEBAUTHN);
        passkey.setEnabled(true);
        passkey.setPreferred(true);
        passkey.setCreatedAt(now.plusSeconds(1));
        passkey.setUpdatedAt(now.plusSeconds(1));
        userMfaMethodRepository.saveAndFlush(passkey);

        var result = mfaService.setPreferredMethod(
                target.getId(), MfaMethod.EMAIL_OTP, "target-current-password-123");

        assertEquals(HttpStatus.OK, result.status());
        UserMfaMethodEntity updatedEmail =
                userMfaMethodRepository.findByUserIdAndMethod(
                        target.getId(), MfaMethod.EMAIL_OTP).orElseThrow();
        UserMfaMethodEntity updatedPasskey =
                userMfaMethodRepository.findByUserIdAndMethod(
                        target.getId(), MfaMethod.WEBAUTHN).orElseThrow();
        assertTrue(updatedEmail.isPreferred());
        assertFalse(updatedPasskey.isPreferred());
    }

    @Test
    void distributedPasswordFailuresRequireStepUpWithoutLockingOutTheAccount()
            throws Exception {
        UserEntity target = createVerifiedUser("target-current-password-123");

        for (int source = 1; source <= 5; source++) {
            String sourceAddress = "192.0.2." + source;
            mockMvc.perform(post("/api/v1/auth/login")
                            .with(request -> {
                                request.setRemoteAddr(sourceAddress);
                                return request;
                            })
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"email":"%s","password":"wrong-password"}
                                    """.formatted(target.getEmail())))
                    .andExpect(status().isUnauthorized());
        }

        UserEntity riskFlagged = userRepository.findById(target.getId()).orElseThrow();
        assertNull(riskFlagged.getAccountLockedUntil());
        assertTrue(riskFlagged.getFailedAuthenticationRiskUntil()
                .isAfter(java.time.Instant.now()));

        AuthServiceResult pending = authService.login(
                new LoginRequest(target.getEmail(), "target-current-password-123"));
        assertEquals(HttpStatus.ACCEPTED, pending.status());
        assertEquals(MfaMethod.EMAIL_OTP, pending.mfaChallenge().method());
        assertNull(pending.accessToken());
        assertNull(pending.refreshToken());

        EmailMessageEvent codeEmail = emailDelivery.last(EmailEventType.MFA_ONE_TIME_CODE);
        String marker = "complete sign-in to your Integration Portal account: ";
        int codeStart = codeEmail.body().indexOf(marker) + marker.length();
        String code = codeEmail.body().substring(codeStart, codeStart + 8);
        AuthServiceResult authenticated = authService.verifyMfaOtpLogin(
                pending.mfaChallenge().challengeId(), code);

        assertEquals(HttpStatus.OK, authenticated.status());
        UserEntity recovered = userRepository.findById(target.getId()).orElseThrow();
        assertNull(recovered.getFailedAuthenticationRiskUntil());
        assertNull(recovered.getAccountLockedUntil());
        assertEquals(0, recovered.getFailedLoginAttempts());
    }

    @Test
    void passwordChangeInvalidatesOutstandingMfaChallenge() {
        UserEntity target = createVerifiedUser("target-current-password-123");
        UserMfaMethodEntity emailMfa = new UserMfaMethodEntity();
        emailMfa.setId(UUID.randomUUID());
        emailMfa.setUserId(target.getId());
        emailMfa.setMethod(MfaMethod.EMAIL_OTP);
        emailMfa.setEnabled(true);
        emailMfa.setPreferred(true);
        emailMfa.setCreatedAt(java.time.Instant.now());
        emailMfa.setUpdatedAt(java.time.Instant.now());
        userMfaMethodRepository.saveAndFlush(emailMfa);

        AuthServiceResult pending = authService.login(
                new LoginRequest(target.getEmail(), "target-current-password-123"));
        EmailMessageEvent codeEmail = emailDelivery.last(EmailEventType.MFA_ONE_TIME_CODE);
        String marker = "complete sign-in to your Integration Portal account: ";
        int codeStart = codeEmail.body().indexOf(marker) + marker.length();
        String code = codeEmail.body().substring(codeStart, codeStart + 8);

        assertEquals(
                HttpStatus.OK,
                userService.changePassword(
                        target.getId(),
                        "target-current-password-123",
                        "target-new-password-456").status());
        assertEquals(
                HttpStatus.UNAUTHORIZED,
                authService.verifyMfaOtpLogin(
                        pending.mfaChallenge().challengeId(), code).status());
        assertTrue(refreshTokenRepository.findByUserIdAndRevokedAtIsNull(target.getId()).isEmpty());
    }

    @Test
    void passkeyEnrollmentEndpointReturnsWebAuthnCreationOptions() throws Exception {
        UserEntity target = createVerifiedUser("target-current-password-123");
        AuthServiceResult login = authService.login(
                new LoginRequest(target.getEmail(), "target-current-password-123"));

        String response = mockMvc.perform(post("/api/v1/auth/mfa/passkeys/enroll/options")
                        .header("Authorization", "Bearer " + login.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword":"target-current-password-123"}
                                """))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.data.method").value("WEBAUTHN"))
                .andExpect(jsonPath("$.data.options.challenge")
                        .value(matchesPattern("^[A-Za-z0-9_-]+$")))
                .andExpect(jsonPath("$.data.options.user.id")
                        .value(matchesPattern("^[A-Za-z0-9_-]+$")))
                .andExpect(jsonPath("$.data.options.timeout").isNumber())
                .andExpect(jsonPath("$.data.options.attestation").isString())
                .andExpect(jsonPath("$.data.options.authenticatorSelection.residentKey").isString())
                .andExpect(jsonPath("$.data.options.authenticatorSelection.userVerification").isString())
                .andExpect(jsonPath("$.data.options.pubKeyCredParams[0].type").value("public-key"))
                .andExpect(jsonPath("$.data.options.pubKeyCredParams[0].alg").isNumber())
                .andExpect(jsonPath("$.data.options.extensions.credProps").value(true))
                .andExpect(jsonPath("$.data.options.rp.id").value("localhost"))
                .andExpect(jsonPath("$.data.options.rp.name").value("Integration Portal"))
                .andReturn()
                .getResponse()
                .getContentAsString();

        var responseJson = webAuthnObjectMapper.readTree(response);
        UUID challengeId = UUID.fromString(
                responseJson.get("data").get("challengeId").asText());
        var challenge = mfaChallengeRepository.findById(challengeId).orElseThrow();
        var storedOptions = webAuthnObjectMapper.readTree(challenge.getOptionsJson());
        assertTrue(storedOptions.get("challenge").isString());
        assertEquals(
                responseJson.get("data").get("options").get("challenge").asText(),
                storedOptions.get("challenge").asText());
        assertEquals(
                responseJson.get("data").get("options").get("user").get("id").asText(),
                storedOptions.get("user").get("id").asText());
    }

    @Test
    void registrationRequiresOneTimeEmailVerificationBeforeLogin() throws Exception {
        String email = "verify-" + UUID.randomUUID() + "@example.com";
        String requestBody = """
                {"email":"%s","password":"unique-password-123"}
                """.formatted(email);
        String firstRegistration = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isAccepted())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String duplicateRegistration = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isAccepted())
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertEquals(firstRegistration, duplicateRegistration);

        UserEntity user = userRepository.findGlobalByEmail(email).orElseThrow();
        createdUserIds.add(user.getId());
        assertFalse(user.isEmailVerified());
        assertEquals(
                1L,
                verificationTokenRepository.findAll().stream()
                        .filter(token -> token.getUserId().equals(user.getId()))
                        .count());
        assertTrue(emailDelivery.has(EmailEventType.REGISTRATION_PENDING_VERIFICATION));
        assertEquals(
                HttpStatus.UNAUTHORIZED,
                authService.login(new LoginRequest(email, "unique-password-123")).status());

        EmailMessageEvent verification = emailDelivery.last(EmailEventType.REGISTRATION_VERIFICATION);
        String token = tokenFromBody(verification.body());
        EmailVerificationTokenEntity storedToken = verificationTokenRepository.findAll().stream()
                .filter(item -> item.getUserId().equals(user.getId()))
                .findFirst()
                .orElseThrow();
        assertStoredHashMatchesToken(storedToken, token);

        mockMvc.perform(get("/api/v1/auth/email/verify").param("token", token))
                .andExpect(status().isOk())
                .andExpect(result -> assertTrue(result.getResponse().getContentAsString()
                        .contains("Confirm email")));
        assertFalse(userRepository.findById(user.getId()).orElseThrow().isEmailVerified());

        mockMvc.perform(post("/api/v1/auth/email/verify").param("token", token))
                .andExpect(status().isOk());
        assertTrue(userRepository.findById(user.getId()).orElseThrow().isEmailVerified());
        assertEquals(
                HttpStatus.OK,
                authService.login(new LoginRequest(email, "unique-password-123")).status());
        assertNotNull(emailDelivery.last(EmailEventType.NEW_SESSION));
    }

    @Test
    void registrationVerificationAndEmailChangeRevokeTheOriginalSession() throws Exception {
        String oldEmail = "lifecycle-" + UUID.randomUUID() + "@example.com";
        String password = "unique-password-123";
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"%s"}
                                """.formatted(oldEmail, password)))
                .andExpect(status().isAccepted());

        UserEntity user = userRepository.findGlobalByEmail(oldEmail).orElseThrow();
        createdUserIds.add(user.getId());
        assertFalse(user.isEmailVerified());
        assertEquals(
                HttpStatus.UNAUTHORIZED,
                authService.login(new LoginRequest(oldEmail, password)).status());

        EmailMessageEvent registrationEmail =
                emailDelivery.last(EmailEventType.REGISTRATION_VERIFICATION);
        assertEquals(oldEmail, registrationEmail.recipient());
        String registrationToken = tokenFromBody(registrationEmail.body());
        mockMvc.perform(post("/api/v1/auth/email/verify")
                        .param("token", registrationToken))
                .andExpect(status().isOk());
        assertTrue(userRepository.findById(user.getId()).orElseThrow().isEmailVerified());

        String loginResponse = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"%s"}
                                """.formatted(oldEmail, password)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String originalAccessToken = webAuthnObjectMapper.readTree(loginResponse)
                .path("data")
                .path("accessToken")
                .asText();
        assertFalse(originalAccessToken.isBlank());

        String newEmail = "changed-" + UUID.randomUUID() + "@example.com";
        mockMvc.perform(post("/api/v1/auth/email/change")
                        .header("Authorization", "Bearer " + originalAccessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword":"%s","newEmail":"%s"}
                                """.formatted(password, newEmail)))
                .andExpect(status().isAccepted());
        UserEntity pending = userRepository.findById(user.getId()).orElseThrow();
        assertEquals(oldEmail, pending.getEmail());
        assertEquals(newEmail, pending.getPendingEmail());

        EmailMessageEvent emailChangeVerification =
                emailDelivery.last(EmailEventType.EMAIL_CHANGE_VERIFICATION);
        assertEquals(newEmail, emailChangeVerification.recipient());
        String emailChangeToken = tokenFromBody(emailChangeVerification.body());
        mockMvc.perform(post("/api/v1/auth/email/verify")
                        .param("token", emailChangeToken))
                .andExpect(status().isOk());

        UserEntity updated = userRepository.findById(user.getId()).orElseThrow();
        assertEquals(newEmail, updated.getEmail());
        assertNull(updated.getPendingEmail());
        assertTrue(updated.isEmailVerified());
        assertEquals(oldEmail, emailDelivery.last(EmailEventType.EMAIL_CHANGED).recipient());
        assertEquals(
                HttpStatus.UNAUTHORIZED,
                authService.login(new LoginRequest(oldEmail, password)).status());
        assertTrue(refreshTokenRepository
                .findByUserIdAndRevokedAtIsNull(user.getId())
                .isEmpty());

        mockMvc.perform(get("/api/v1/auth/sessions")
                        .header("Authorization", "Bearer " + originalAccessToken))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"%s"}
                                """.formatted(newEmail, password)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.refreshToken").isNotEmpty());
        assertEquals(
                1,
                refreshTokenRepository.findByUserIdAndRevokedAtIsNull(user.getId()).size());
    }

    @Test
    void registrationForAnExistingAccountSendsOnlyOneSpecificNoticeToItsMailbox()
            throws Exception {
        UserEntity existing = createVerifiedUser("existing-account-password-123");
        String requestBody = """
                {"email":"%s","password":"attempted-registration-password-456"}
                """.formatted(existing.getEmail());

        String firstResponse = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isAccepted())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String secondResponse = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isAccepted())
                .andReturn()
                .getResponse()
                .getContentAsString();

        assertEquals(firstResponse, secondResponse);
        assertEquals(1, emailDelivery.count(EmailEventType.REGISTRATION_ALREADY_EXISTS));
        EmailMessageEvent notice =
                emailDelivery.last(EmailEventType.REGISTRATION_ALREADY_EXISTS);
        assertEquals(existing.getEmail(), notice.recipient());
        assertTrue(notice.body().contains("an account is already registered here"));
        assertTrue(notice.body().contains("No new account was created"));
        assertFalse(notice.body().contains("attempted-registration-password-456"));
        assertEquals(
                HttpStatus.OK,
                authService.login(new LoginRequest(
                        existing.getEmail(), "existing-account-password-123")).status());
        assertTrue(verificationTokenRepository.findAll().stream()
                .noneMatch(token -> token.getUserId().equals(existing.getId())));
    }

    @Test
    void emailChangeKeepsOldAddressUntilNewAddressIsVerifiedAndNotifiesOldAddress()
            throws Exception {
        UserEntity user = createVerifiedUser("current-password-123");
        String newEmail = "changed-" + UUID.randomUUID() + "@example.com";

        var result = userService.requestEmailChange(
                user.getId(),
                user.getId(),
                "current-password-123",
                newEmail,
                false);

        assertEquals(HttpStatus.ACCEPTED, result.status());
        UserEntity pending = userRepository.findById(user.getId()).orElseThrow();
        assertEquals("verified-" + user.getId() + "@example.com", pending.getEmail());
        assertEquals(newEmail, pending.getPendingEmail());
        EmailMessageEvent confirmation =
                emailDelivery.last(EmailEventType.EMAIL_CHANGE_VERIFICATION);
        assertEquals(newEmail, confirmation.recipient());
        String token = tokenFromBody(confirmation.body());

        mockMvc.perform(post("/api/v1/auth/email/verify").param("token", token))
                .andExpect(status().isOk());

        UserEntity updated = userRepository.findById(user.getId()).orElseThrow();
        assertEquals(newEmail, updated.getEmail());
        assertNull(updated.getPendingEmail());
        EmailMessageEvent notice = emailDelivery.last(EmailEventType.EMAIL_CHANGED);
        assertEquals("verified-" + user.getId() + "@example.com", notice.recipient());
    }

    @Test
    void passwordChangeSendsSecurityNoticeAfterCommit() {
        UserEntity user = createVerifiedUser("current-password-123");

        var result = userService.changePassword(
                user.getId(), "current-password-123", "new-password-123");

        assertEquals(HttpStatus.OK, result.status());
        EmailMessageEvent notice = emailDelivery.last(EmailEventType.PASSWORD_CHANGED);
        assertEquals(user.getEmail(), notice.recipient());
    }

    @Test
    void emergencyPasswordRandomizationLocksAccountUntilSupportAuthorizedRecovery()
            throws Exception {
        UserEntity admin = createVerifiedUser("admin-current-password-123");
        userRoleService.replaceUserRoles(admin.getId(), null, List.of(UserRole.ADMIN.name()));
        UserEntity target = createVerifiedUser("target-current-password-123");
        var adminLogin = authService.login(
                new LoginRequest(admin.getEmail(), "admin-current-password-123"));
        var targetLogin = authService.login(
                new LoginRequest(target.getEmail(), "target-current-password-123"));
        assertEquals(HttpStatus.OK, adminLogin.status());
        assertEquals(HttpStatus.OK, targetLogin.status());

        String oldPasswordHash = target.getPassword();
        mockMvc.perform(post(
                                "/api/v1/admin/users/{userId}/security/force-password-reset",
                                target.getId())
                        .header("Authorization", "Bearer " + adminLogin.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "currentPassword":"admin-current-password-123",
                                  "reason":"Suspected credential compromise",
                                  "notificationMessage":"We detected activity that may put your account at risk. Contact support using the verified phone number on file."
                                }
                                """))
                .andExpect(status().isAccepted());

        UserEntity forced = userRepository.findById(target.getId()).orElseThrow();
        assertTrue(forced.isPasswordResetRequired());
        assertTrue(forced.isPasswordResetSupportRequired());
        assertNotEquals(oldPasswordHash, forced.getPassword());
        assertEquals(
                1,
                passwordResetAuditRepository.findAll().stream()
                        .filter(audit -> target.getId().equals(audit.getTargetUserId())
                                && "EMERGENCY_RANDOMIZED".equals(audit.getAction())
                                && "Suspected credential compromise".equals(audit.getReason()))
                        .count());
        mockMvc.perform(get("/api/v1/auth/sessions")
                        .header("Authorization", "Bearer " + targetLogin.accessToken()))
                .andExpect(status().isUnauthorized());
        assertEquals(
                HttpStatus.UNAUTHORIZED,
                authService.login(new LoginRequest(
                        target.getEmail(), "target-current-password-123")).status());

        mockMvc.perform(post("/api/v1/auth/password/reset/request")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s"}
                                """.formatted(target.getEmail())))
                .andExpect(status().isAccepted());
        assertTrue(passwordResetTokenRepository.findAll().stream()
                .noneMatch(item -> item.getUserId().equals(target.getId())));
        assertFalse(emailDelivery.has(EmailEventType.PASSWORD_RESET_REQUESTED));

        EmailMessageEvent emergencyNotice =
                emailDelivery.last(EmailEventType.EMERGENCY_PASSWORD_RESET);
        assertEquals(target.getEmail(), emergencyNotice.recipient());
        assertTrue(emergencyNotice.body().contains("We detected activity"));
        assertFalse(emergencyNotice.body().contains("token="));
        assertFalse(emergencyNotice.body().contains("target-current-password-123"));

        mockMvc.perform(post(
                                "/api/v1/admin/users/{userId}/password/recovery/authorize",
                                target.getId())
                        .header("Authorization", "Bearer " + adminLogin.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "currentPassword":"admin-current-password-123",
                                  "supportCaseReference":"SUP-1234"
                                }
                                """))
                .andExpect(status().isAccepted());
        assertTrue(userRepository.findById(target.getId()).orElseThrow()
                .isPasswordResetRequired());

        EmailMessageEvent resetEmail =
                emailDelivery.last(EmailEventType.PASSWORD_RESET_SUPPORT_AUTHORIZED);
        String token = tokenFromBody(resetEmail.body());
        PasswordResetTokenEntity storedToken = passwordResetTokenRepository.findAll().stream()
                .filter(item -> item.getUserId().equals(target.getId()))
                .findFirst()
                .orElseThrow();
        assertStoredHashMatchesToken(storedToken, token);
        mockMvc.perform(post("/api/v1/auth/password/reset")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("token", token)
                        .param("newPassword", "target-current-password-123"))
                .andExpect(status().isBadRequest())
                .andExpect(result -> {
                    String page = result.getResponse().getContentAsString();
                    assertTrue(page.contains(
                            "This password was previously invalidated during an emergency reset."));
                    assertTrue(page.contains("name=\"newPassword\""));
                    assertTrue(page.contains("name=\"token\" value=\"" + token + "\""));
                    assertTrue(page.contains(">Set password</button>"));
                    assertFalse(page.contains("target-current-password-123"));
                });
        assertNull(passwordResetTokenRepository.findByTokenHash(
                storedToken.getTokenHash()).orElseThrow().getConsumedAt());
        mockMvc.perform(get("/api/v1/auth/password/reset").param("token", token))
                .andExpect(status().isOk())
                .andExpect(result -> assertTrue(result.getResponse().getContentAsString()
                        .contains("Set password")));
        mockMvc.perform(post("/api/v1/auth/password/reset")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .header("Origin", "null")
                        .header("Sec-Fetch-Site", "same-origin")
                        .header("Sec-Fetch-Mode", "navigate")
                        .header("Sec-Fetch-Dest", "document")
                        .header("Sec-Fetch-User", "?1")
                        .param("token", token)
                        .param("newPassword", "target-new-password-456"))
                .andExpect(status().isOk());

        assertFalse(userRepository.findById(target.getId()).orElseThrow()
                .isPasswordResetRequired());
        assertFalse(userRepository.findById(target.getId()).orElseThrow()
                .isPasswordResetSupportRequired());
        assertNotNull(passwordResetTokenRepository.findByTokenHash(
                storedToken.getTokenHash()).orElseThrow().getConsumedAt());
        mockMvc.perform(post("/api/v1/auth/password/reset")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("token", token)
                        .param("newPassword", "target-another-password-789"))
                .andExpect(status().isBadRequest());
        assertEquals(
                HttpStatus.UNAUTHORIZED,
                authService.login(new LoginRequest(
                        target.getEmail(), "target-current-password-123")).status());
        assertEquals(
                HttpStatus.OK,
                authService.login(new LoginRequest(
                        target.getEmail(), "target-new-password-456")).status());
        assertEquals(
                HttpStatus.BAD_REQUEST,
                userService.changePassword(
                        target.getId(),
                        "target-new-password-456",
                        "target-current-password-123").status());
    }

    @Test
    void adminAssistedMfaRecoveryRevokesSessionsAndRequiresReenrollment() throws Exception {
        UserEntity admin = createVerifiedUser("admin-current-password-123");
        userRoleService.replaceUserRoles(admin.getId(), null, List.of(UserRole.ADMIN.name()));
        UserEntity target = createVerifiedUser("target-current-password-123");
        var adminLogin = authService.login(
                new LoginRequest(admin.getEmail(), "admin-current-password-123"));
        var targetLogin = authService.login(
                new LoginRequest(target.getEmail(), "target-current-password-123"));
        enableEmailOtpForLogin(target);
        target.setFailedMfaAttempts(3);
        target.setMfaFailureWindowStartedAt(java.time.Instant.now().minusSeconds(30));
        target.setFailedAuthenticationRiskUntil(java.time.Instant.now().plusSeconds(600));
        userRepository.saveAndFlush(target);

        mockMvc.perform(post(
                                "/api/v1/admin/users/{userId}/security/mfa/force-reset",
                                target.getId())
                        .header("Authorization", "Bearer " + adminLogin.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "currentPassword":"admin-current-password-123",
                                  "supportCaseReference":"MFA-SUP-101"
                                }
                                """))
                .andExpect(status().isAccepted());

        UserEntity recovered = userRepository.findById(target.getId()).orElseThrow();
        assertTrue(recovered.isMfaRecoveryRequired());
        assertEquals(0, recovered.getFailedMfaAttempts());
        assertNull(recovered.getMfaFailureWindowStartedAt());
        assertNull(recovered.getFailedAuthenticationRiskUntil());
        assertTrue(userMfaMethodRepository
                .findByUserIdAndMethod(target.getId(), MfaMethod.EMAIL_OTP)
                .isEmpty());
        assertTrue(refreshTokenRepository.findByUserIdAndRevokedAtIsNull(target.getId()).isEmpty());
        assertTrue(emailDelivery.has(EmailEventType.MFA_RECOVERY_ADMIN_RESET));
        assertRecoveryAudit(
                admin.getId(), target.getId(), "ADMIN_RESET", "MFA-SUP-101");
        mockMvc.perform(get("/api/v1/auth/sessions")
                        .header("Authorization", "Bearer " + targetLogin.accessToken()))
                .andExpect(status().isUnauthorized());

        AuthServiceResult pending = authService.login(
                new LoginRequest(target.getEmail(), "target-current-password-123"));
        assertEquals(HttpStatus.ACCEPTED, pending.status());
        assertEquals(MfaMethod.EMAIL_OTP, pending.mfaChallenge().method());
    }

    @Test
    void adminWithoutRecoveryPermissionCannotResetOrAuthorizeMfa() throws Exception {
        UserEntity admin = createVerifiedUser("admin-current-password-123");
        UserEntity target = createVerifiedUser("target-current-password-123");
        var adminLogin = authService.login(
                new LoginRequest(admin.getEmail(), "admin-current-password-123"));
        var targetLogin = authService.login(
                new LoginRequest(target.getEmail(), "target-current-password-123"));
        enableEmailOtpForLogin(target);
        int activeRefreshTokens =
                refreshTokenRepository.findByUserIdAndRevokedAtIsNull(target.getId()).size();

        postAdminRecoveryRequest(
                "/api/v1/admin/users/{userId}/security/mfa/force-reset",
                target.getId(),
                adminLogin.accessToken(),
                "admin-current-password-123",
                "MFA-SUP-104",
                403);
        postAdminRecoveryRequest(
                "/api/v1/admin/users/{userId}/security/mfa/recovery/authorize",
                target.getId(),
                adminLogin.accessToken(),
                "admin-current-password-123",
                "MFA-SUP-105",
                403);

        assertRecoveryStateUnchanged(target, activeRefreshTokens);
        mockMvc.perform(get("/api/v1/auth/sessions")
                        .header("Authorization", "Bearer " + targetLogin.accessToken()))
                .andExpect(status().isOk());
    }

    @Test
    void adminWithRecoveryPermissionButWrongPasswordCannotChangeTarget() throws Exception {
        UserEntity admin = createVerifiedUser("admin-current-password-123");
        userRoleService.replaceUserRoles(admin.getId(), null, List.of(UserRole.ADMIN.name()));
        UserEntity target = createVerifiedUser("target-current-password-123");
        var adminLogin = authService.login(
                new LoginRequest(admin.getEmail(), "admin-current-password-123"));
        var targetLogin = authService.login(
                new LoginRequest(target.getEmail(), "target-current-password-123"));
        enableEmailOtpForLogin(target);
        int activeRefreshTokens =
                refreshTokenRepository.findByUserIdAndRevokedAtIsNull(target.getId()).size();

        postAdminRecoveryRequest(
                "/api/v1/admin/users/{userId}/security/mfa/force-reset",
                target.getId(),
                adminLogin.accessToken(),
                "incorrect-admin-password",
                "MFA-SUP-106",
                401);
        postAdminRecoveryRequest(
                "/api/v1/admin/users/{userId}/security/mfa/recovery/authorize",
                target.getId(),
                adminLogin.accessToken(),
                "incorrect-admin-password",
                "MFA-SUP-107",
                401);

        assertRecoveryStateUnchanged(target, activeRefreshTokens);
        mockMvc.perform(get("/api/v1/auth/sessions")
                        .header("Authorization", "Bearer " + targetLogin.accessToken()))
                .andExpect(status().isOk());
    }

    @Test
    void emailLinkMfaRecoveryIsSingleUseAndRequiresReenrollment() throws Exception {
        UserEntity admin = createVerifiedUser("admin-current-password-123");
        userRoleService.replaceUserRoles(admin.getId(), null, List.of(UserRole.ADMIN.name()));
        UserEntity target = createVerifiedUser("target-current-password-123");
        var adminLogin = authService.login(
                new LoginRequest(admin.getEmail(), "admin-current-password-123"));
        var targetLogin = authService.login(
                new LoginRequest(target.getEmail(), "target-current-password-123"));
        enableEmailOtpForLogin(target);

        mockMvc.perform(post(
                                "/api/v1/admin/users/{userId}/security/mfa/recovery/authorize",
                                target.getId())
                        .header("Authorization", "Bearer " + adminLogin.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "currentPassword":"admin-current-password-123",
                                  "supportCaseReference":"MFA-SUP-102"
                                }
                                """))
                .andExpect(status().isAccepted());

        assertRecoveryAudit(
                admin.getId(), target.getId(), "EMAIL_LINK_AUTHORIZED", "MFA-SUP-102");
        EmailMessageEvent recoveryEmail = emailDelivery.last(EmailEventType.MFA_RECOVERY_LINK);
        assertEquals(target.getEmail(), recoveryEmail.recipient());
        String token = tokenFromBody(recoveryEmail.body());
        var storedToken = mfaRecoveryTokenRepository.findAll().stream()
                .filter(item -> item.getUserId().equals(target.getId()))
                .findFirst()
                .orElseThrow();
        assertStoredHashMatchesToken(storedToken, token);
        assertEquals(
                15 * 60,
                java.time.Duration.between(
                        storedToken.getCreatedAt(), storedToken.getExpiresAt()).getSeconds());
        assertNull(storedToken.getConsumedAt());
        assertTrue(refreshTokenRepository.findByUserIdAndRevokedAtIsNull(target.getId()).isEmpty());

        mockMvc.perform(get("/api/v1/auth/mfa/recovery").param("token", token))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Reset MFA factors")));
        assertNull(mfaRecoveryTokenRepository.findById(storedToken.getId())
                .orElseThrow()
                .getConsumedAt());

        mockMvc.perform(post("/api/v1/auth/mfa/recovery")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("token", token))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("MFA recovery complete")));

        assertTrue(userRepository.findById(target.getId()).orElseThrow()
                .isMfaRecoveryRequired());
        assertTrue(userMfaMethodRepository
                .findByUserIdAndMethod(target.getId(), MfaMethod.EMAIL_OTP)
                .isEmpty());
        assertNotNull(mfaRecoveryTokenRepository.findById(storedToken.getId())
                .orElseThrow()
                .getConsumedAt());
        assertTrue(emailDelivery.has(EmailEventType.MFA_RECOVERY_COMPLETED));
        assertRecoveryAudit(
                target.getId(), target.getId(), "EMAIL_LINK_COMPLETED", "MFA-SUP-102");
        mockMvc.perform(get("/api/v1/auth/sessions")
                        .header("Authorization", "Bearer " + targetLogin.accessToken()))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/auth/mfa/recovery")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("token", token))
                .andExpect(status().isBadRequest());
        assertEquals(
                HttpStatus.ACCEPTED,
                authService.login(new LoginRequest(
                        target.getEmail(), "target-current-password-123")).status());
    }

    @Test
    void concurrentEmailRecoveryRequestsConsumeTokenExactlyOnce() throws Exception {
        UserEntity admin = createVerifiedUser("admin-current-password-123");
        userRoleService.replaceUserRoles(admin.getId(), null, List.of(UserRole.ADMIN.name()));
        UserEntity target = createVerifiedUser("target-current-password-123");
        var adminLogin = authService.login(
                new LoginRequest(admin.getEmail(), "admin-current-password-123"));
        var targetLogin = authService.login(
                new LoginRequest(target.getEmail(), "target-current-password-123"));
        enableEmailOtpForLogin(target);

        mockMvc.perform(post(
                                "/api/v1/admin/users/{userId}/security/mfa/recovery/authorize",
                                target.getId())
                        .header("Authorization", "Bearer " + adminLogin.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "currentPassword":"admin-current-password-123",
                                  "supportCaseReference":"MFA-SUP-104"
                                }
                                """))
                .andExpect(status().isAccepted());

        String token = tokenFromBody(
                emailDelivery.last(EmailEventType.MFA_RECOVERY_LINK).body());
        var storedToken = mfaRecoveryTokenRepository.findAll().stream()
                .filter(item -> item.getUserId().equals(target.getId()))
                .findFirst()
                .orElseThrow();
        assertStoredHashMatchesToken(storedToken, token);
        assertNull(storedToken.getConsumedAt());

        int requestCount = 5;
        CountDownLatch ready = new CountDownLatch(requestCount);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(requestCount);
        List<Integer> statuses = new ArrayList<>(requestCount);
        try {
            List<Future<Integer>> attempts = new ArrayList<>(requestCount);
            for (int i = 0; i < requestCount; i++) {
                attempts.add(executor.submit(() -> {
                    ready.countDown();
                    if (!start.await(10, TimeUnit.SECONDS)) {
                        throw new IllegalStateException("Concurrent recovery requests did not start");
                    }
                    return mockMvc.perform(post("/api/v1/auth/mfa/recovery")
                                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                                    .param("token", token))
                            .andReturn()
                            .getResponse()
                            .getStatus();
                }));
            }

            assertTrue(ready.await(10, TimeUnit.SECONDS),
                    "All concurrent recovery requests should be ready");
            start.countDown();
            for (Future<Integer> attempt : attempts) {
                statuses.add(attempt.get(30, TimeUnit.SECONDS));
            }
        } finally {
            start.countDown();
            executor.shutdownNow();
        }

        assertEquals(1, statuses.stream()
                .filter(status -> status == HttpStatus.OK.value())
                .count());
        assertEquals(4, statuses.stream()
                .filter(status -> status == HttpStatus.BAD_REQUEST.value())
                .count());
        assertTrue(statuses.stream().allMatch(status ->
                status == HttpStatus.OK.value() || status == HttpStatus.BAD_REQUEST.value()));

        assertTrue(userRepository.findById(target.getId()).orElseThrow()
                .isMfaRecoveryRequired());
        assertTrue(userMfaMethodRepository
                .findByUserIdAndMethod(target.getId(), MfaMethod.EMAIL_OTP)
                .isEmpty());
        assertNotNull(mfaRecoveryTokenRepository.findById(storedToken.getId())
                .orElseThrow()
                .getConsumedAt());
        assertEquals(1, mfaRecoveryAuditRepository.findAll().stream()
                .filter(audit -> target.getId().equals(audit.getTargetUserId())
                        && "EMAIL_LINK_COMPLETED".equals(audit.getAction())
                        && "MFA-SUP-104".equals(audit.getSupportCaseReference()))
                .count());
        assertEquals(1, emailDelivery.count(EmailEventType.MFA_RECOVERY_COMPLETED));
        assertTrue(refreshTokenRepository
                .findByUserIdAndRevokedAtIsNull(target.getId())
                .isEmpty());
        mockMvc.perform(get("/api/v1/auth/sessions")
                        .header("Authorization", "Bearer " + targetLogin.accessToken()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void expiredEmailMfaRecoveryLinkDoesNotResetFactors() throws Exception {
        UserEntity admin = createVerifiedUser("admin-current-password-123");
        userRoleService.replaceUserRoles(admin.getId(), null, List.of(UserRole.ADMIN.name()));
        UserEntity target = createVerifiedUser("target-current-password-123");
        var adminLogin = authService.login(
                new LoginRequest(admin.getEmail(), "admin-current-password-123"));
        enableEmailOtpForLogin(target);

        mockMvc.perform(post(
                                "/api/v1/admin/users/{userId}/security/mfa/recovery/authorize",
                                target.getId())
                        .header("Authorization", "Bearer " + adminLogin.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "currentPassword":"admin-current-password-123",
                                  "supportCaseReference":"MFA-SUP-103"
                                }
                                """))
                .andExpect(status().isAccepted());

        var storedToken = mfaRecoveryTokenRepository.findAll().stream()
                .filter(item -> item.getUserId().equals(target.getId()))
                .findFirst()
                .orElseThrow();
        storedToken.setExpiresAt(java.time.Instant.now().minusSeconds(1));
        mfaRecoveryTokenRepository.saveAndFlush(storedToken);
        String token = tokenFromBody(emailDelivery.last(EmailEventType.MFA_RECOVERY_LINK).body());

        mockMvc.perform(post("/api/v1/auth/mfa/recovery")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("token", token))
                .andExpect(status().isBadRequest());

        assertFalse(userRepository.findById(target.getId()).orElseThrow()
                .isMfaRecoveryRequired());
        assertTrue(userMfaMethodRepository
                .findByUserIdAndMethod(target.getId(), MfaMethod.EMAIL_OTP)
                .isPresent());
        assertNull(mfaRecoveryTokenRepository.findById(storedToken.getId())
                .orElseThrow()
                .getConsumedAt());
        assertFalse(emailDelivery.has(EmailEventType.MFA_RECOVERY_COMPLETED));
    }

    @Test
    void userInitiatedPasswordResetKeepsSessionsUntilUserCompletesReset() throws Exception {
        UserEntity target = createVerifiedUser("target-current-password-123");
        var targetLogin = authService.login(
                new LoginRequest(target.getEmail(), "target-current-password-123"));
        target.setFailedLoginAttempts(5);
        target.setLoginFailureWindowStartedAt(java.time.Instant.now().minusSeconds(60));
        target.setFailedAuthenticationRiskUntil(java.time.Instant.now().plusSeconds(600));
        userRepository.saveAndFlush(target);

        mockMvc.perform(post("/api/v1/auth/password/reset/request")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s"}
                                """.formatted(target.getEmail())))
                .andExpect(status().isAccepted());

        assertFalse(userRepository.findById(target.getId()).orElseThrow()
                .isPasswordResetRequired());
        mockMvc.perform(get("/api/v1/auth/sessions")
                        .header("Authorization", "Bearer " + targetLogin.accessToken()))
                .andExpect(status().isOk());
        AuthServiceResult pendingStepUp = authService.login(new LoginRequest(
                target.getEmail(), "target-current-password-123"));
        assertEquals(HttpStatus.ACCEPTED, pendingStepUp.status());
        assertNull(pendingStepUp.accessToken());
        assertNull(pendingStepUp.refreshToken());

        String token = tokenFromBody(
                emailDelivery.last(EmailEventType.PASSWORD_RESET_REQUESTED).body());
        mockMvc.perform(post("/api/v1/auth/password/reset")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("token", token)
                        .param("newPassword", "target-new-password-456"))
                .andExpect(status().isOk());
        UserEntity recoveredUser = userRepository.findById(target.getId()).orElseThrow();
        assertNull(recoveredUser.getFailedAuthenticationRiskUntil());
        assertEquals(0, recoveredUser.getFailedLoginAttempts());
        mockMvc.perform(get("/api/v1/auth/sessions")
                        .header("Authorization", "Bearer " + targetLogin.accessToken()))
                .andExpect(status().isUnauthorized());
        assertEquals(
                HttpStatus.UNAUTHORIZED,
                authService.login(new LoginRequest(
                        target.getEmail(), "target-current-password-123")).status());
        assertEquals(
                HttpStatus.OK,
                authService.login(new LoginRequest(
                        target.getEmail(), "target-new-password-456")).status());
    }

    @Test
    void expiredInvalidAndShortPasswordResetAttemptsAreRejected() throws Exception {
        UserEntity target = createVerifiedUser("target-current-password-123");
        mockMvc.perform(post("/api/v1/auth/password/reset/request")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s"}
                                """.formatted(target.getEmail())))
                .andExpect(status().isAccepted());

        String token = tokenFromBody(
                emailDelivery.last(EmailEventType.PASSWORD_RESET_REQUESTED).body());
        PasswordResetTokenEntity storedToken = passwordResetTokenRepository.findAll().stream()
                .filter(item -> item.getUserId().equals(target.getId()))
                .findFirst()
                .orElseThrow();
        mockMvc.perform(post("/api/v1/auth/password/reset")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("token", token)
                        .param("newPassword", "short"))
                .andExpect(status().isBadRequest());
        assertNull(passwordResetTokenRepository.findByTokenHash(
                storedToken.getTokenHash()).orElseThrow().getConsumedAt());

        storedToken.setExpiresAt(java.time.Instant.now().minusSeconds(1));
        passwordResetTokenRepository.saveAndFlush(storedToken);
        mockMvc.perform(post("/api/v1/auth/password/reset")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("token", token)
                        .param("newPassword", "target-new-password-456"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/v1/auth/password/reset")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("token", "A".repeat(43))
                        .param("newPassword", "target-new-password-456"))
                .andExpect(status().isBadRequest());
        assertEquals(
                HttpStatus.OK,
                authService.login(new LoginRequest(
                        target.getEmail(), "target-current-password-123")).status());
    }

    private UserEntity createVerifiedUser(String password) {
        UserEntity user = new UserEntity();
        user.setId(UUID.randomUUID());
        user.setEmail("verified-" + user.getId() + "@example.com");
        user.setPassword(passwordHashService.encode(password));
        user.setIsActive(true);
        user.setEmailVerified(true);
        userRepository.saveAndFlush(user);
        userRoleService.assignInitialRoles(user.getId(), List.of(UserRole.USER.name()));
        createdUserIds.add(user.getId());
        return user;
    }

    private void enableEmailOtpForLogin(UserEntity user) {
        UserMfaMethodEntity emailMfa = new UserMfaMethodEntity();
        emailMfa.setId(UUID.randomUUID());
        emailMfa.setUserId(user.getId());
        emailMfa.setMethod(MfaMethod.EMAIL_OTP);
        emailMfa.setEnabled(true);
        emailMfa.setPreferred(true);
        emailMfa.setCreatedAt(java.time.Instant.now());
        emailMfa.setUpdatedAt(java.time.Instant.now());
        userMfaMethodRepository.saveAndFlush(emailMfa);
    }

    private void postAdminRecoveryRequest(
            String path,
            UUID targetUserId,
            String adminAccessToken,
            String currentPassword,
            String supportCaseReference,
            int expectedStatus)
            throws Exception {
        mockMvc.perform(post(path, targetUserId)
                        .header("Authorization", "Bearer " + adminAccessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "currentPassword":"%s",
                                  "supportCaseReference":"%s"
                                }
                                """.formatted(currentPassword, supportCaseReference)))
                .andExpect(status().is(expectedStatus));
    }

    private void assertRecoveryStateUnchanged(UserEntity target, int activeRefreshTokens) {
        UserEntity persisted = userRepository.findById(target.getId()).orElseThrow();
        assertFalse(persisted.isMfaRecoveryRequired());
        assertTrue(userMfaMethodRepository
                .findByUserIdAndMethod(target.getId(), MfaMethod.EMAIL_OTP)
                .isPresent());
        assertEquals(
                activeRefreshTokens,
                refreshTokenRepository.findByUserIdAndRevokedAtIsNull(target.getId()).size());
        assertTrue(mfaRecoveryTokenRepository.findAll().stream()
                .noneMatch(token -> token.getUserId().equals(target.getId())));
        assertTrue(mfaRecoveryAuditRepository.findAll().stream()
                .noneMatch(audit -> target.getId().equals(audit.getTargetUserId())));
    }

    private void assertRecoveryAudit(
            UUID actorUserId, UUID targetUserId, String action, String supportCaseReference) {
        assertTrue(mfaRecoveryAuditRepository.findAll().stream()
                .anyMatch(audit -> actorUserId.equals(audit.getActorUserId())
                        && targetUserId.equals(audit.getTargetUserId())
                        && action.equals(audit.getAction())
                        && supportCaseReference.equals(audit.getSupportCaseReference())));
    }

    private AuthServiceResult loginWithEmailOtp(UserEntity user) {
        AuthServiceResult pending = authService.login(
                new LoginRequest(user.getEmail(), "target-current-password-123"));
        assertEquals(HttpStatus.ACCEPTED, pending.status());
        String marker = "complete sign-in to your Integration Portal account: ";
        String body = emailDelivery.last(EmailEventType.MFA_ONE_TIME_CODE).body();
        int codeStart = body.indexOf(marker) + marker.length();
        String code = body.substring(codeStart, codeStart + 8);
        assertTrue(code.matches("[0-9]{8}"));

        AuthServiceResult authenticated = authService.verifyMfaOtpLogin(
                pending.mfaChallenge().challengeId(), code);
        assertEquals(HttpStatus.OK, authenticated.status());
        return authenticated;
    }

    private static Bytes webAuthnUserId(UUID userId) {
        ByteBuffer bytes = ByteBuffer.allocate(16)
                .putLong(userId.getMostSignificantBits())
                .putLong(userId.getLeastSignificantBits());
        return new Bytes(bytes.array());
    }

    private static String tokenFromBody(String body) {
        String marker = "token=";
        int tokenStart = body.indexOf(marker);
        if (tokenStart < 0) {
            throw new AssertionError("Email did not contain a token link");
        }
        int valueStart = tokenStart + marker.length();
        int valueEnd = body.indexOf('\n', valueStart);
        return body.substring(valueStart, valueEnd < 0 ? body.length() : valueEnd);
    }

    private static void assertStoredHashMatchesToken(
            EmailVerificationTokenEntity storedToken,
            String rawToken) throws Exception {
        String hash = java.util.HexFormat.of().formatHex(
                java.security.MessageDigest.getInstance("SHA-256")
                        .digest(rawToken.getBytes(StandardCharsets.UTF_8)));
        assertTrue(storedToken.getTokenHash().matches("[0-9a-f]{64}"));
        org.junit.jupiter.api.Assertions.assertEquals(hash, storedToken.getTokenHash());
    }

    private void assertStoredHashMatchesToken(
            PasswordResetTokenEntity storedToken,
            String rawToken) throws Exception {
        String hash = java.util.HexFormat.of().formatHex(
                java.security.MessageDigest.getInstance("SHA-256")
                        .digest(rawToken.getBytes(StandardCharsets.UTF_8)));
        assertTrue(storedToken.getTokenHash().matches("[0-9a-f]{64}"));
        org.junit.jupiter.api.Assertions.assertEquals(hash, storedToken.getTokenHash());
    }

    private void assertStoredHashMatchesToken(
            com.elsyah.tech.javara.entity.auth.MfaRecoveryTokenEntity storedToken,
            String rawToken) throws Exception {
        String hash = java.util.HexFormat.of().formatHex(
                java.security.MessageDigest.getInstance("SHA-256")
                        .digest(rawToken.getBytes(StandardCharsets.UTF_8)));
        assertTrue(storedToken.getTokenHash().matches("[0-9a-f]{64}"));
        org.junit.jupiter.api.Assertions.assertEquals(hash, storedToken.getTokenHash());
    }

    @TestConfiguration
    static class TestMailConfiguration {
        @Bean
        @Primary
        RecordingEmailDelivery recordingEmailDelivery() {
            return new RecordingEmailDelivery();
        }
    }

    static class RecordingEmailDelivery implements EmailDelivery {
        private final List<EmailMessageEvent> sentMessages = new CopyOnWriteArrayList<>();

        @Override
        public void send(String recipient, String subject, String body) {
            sentMessages.add(new EmailMessageEvent(
                    classify(subject, body), recipient, subject, body));
        }

        EmailMessageEvent last(EmailEventType type) {
            return sentMessages.stream()
                    .filter(message -> message.type() == type)
                    .reduce((first, second) -> second)
                    .orElseThrow(() -> new AssertionError("Missing email event " + type));
        }

        boolean has(EmailEventType type) {
            return sentMessages.stream().anyMatch(message -> message.type() == type);
        }

        long count(EmailEventType type) {
            return sentMessages.stream()
                    .filter(message -> message.type() == type)
                    .count();
        }

        void clear() {
            sentMessages.clear();
        }

        private static EmailEventType classify(String subject, String body) {
            if (subject.startsWith("Email verification pending for Integration Portal")) {
                return EmailEventType.REGISTRATION_PENDING_VERIFICATION;
            }
            if (subject.startsWith("Registration request for Integration Portal")) {
                return EmailEventType.REGISTRATION_ALREADY_EXISTS;
            }
            if (subject.contains("Verify your Integration Portal")) {
                return EmailEventType.REGISTRATION_VERIFICATION;
            }
            if (subject.contains("Confirm your Integration Portal")) {
                return EmailEventType.EMAIL_CHANGE_VERIFICATION;
            }
            if (subject.contains("security alert: password reset")) {
                return EmailEventType.EMERGENCY_PASSWORD_RESET;
            }
            if (subject.contains("account recovery authorized")) {
                return EmailEventType.PASSWORD_RESET_SUPPORT_AUTHORIZED;
            }
            if (subject.contains("MFA recovery authorized")) {
                return EmailEventType.MFA_RECOVERY_LINK;
            }
            if (subject.contains("security alert: MFA recovery")) {
                return body.contains("An administrator reset")
                        ? EmailEventType.MFA_RECOVERY_ADMIN_RESET
                        : EmailEventType.MFA_RECOVERY_COMPLETED;
            }
            if (subject.contains("Reset your Integration Portal password")) {
                return EmailEventType.PASSWORD_RESET_REQUESTED;
            }
            if (subject.contains("password changed")) {
                return EmailEventType.PASSWORD_CHANGED;
            }
            if (subject.contains("verification code")
                    || subject.contains("MFA enrollment code")) {
                return EmailEventType.MFA_ONE_TIME_CODE;
            }
            if (subject.contains("email address changed")) {
                return EmailEventType.EMAIL_CHANGED;
            }
            return EmailEventType.NEW_SESSION;
        }
    }
}
