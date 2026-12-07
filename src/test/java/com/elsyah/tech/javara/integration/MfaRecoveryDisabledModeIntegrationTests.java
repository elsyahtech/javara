package com.elsyah.tech.javara.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import com.elsyah.tech.javara.entity.auth.MfaMethod;
import com.elsyah.tech.javara.entity.auth.UserMfaMethodEntity;
import com.elsyah.tech.javara.entity.user.UserEntity;
import com.elsyah.tech.javara.entity.user.UserRole;
import com.elsyah.tech.javara.middleware.tenancy.TenantScopeService;
import com.elsyah.tech.javara.repository.auth.AdminMfaRecoveryAuditRepository;
import com.elsyah.tech.javara.repository.auth.MfaChallengeRepository;
import com.elsyah.tech.javara.repository.auth.MfaRecoveryTokenRepository;
import com.elsyah.tech.javara.repository.auth.RefreshTokenRepository;
import com.elsyah.tech.javara.repository.auth.UserMfaMethodRepository;
import com.elsyah.tech.javara.repository.user.UserRepository;
import com.elsyah.tech.javara.request.auth.LoginRequest;
import com.elsyah.tech.javara.service.auth.AuthService;
import com.elsyah.tech.javara.service.email.EmailEventType;
import com.elsyah.tech.javara.service.user.UserRoleService;
import com.elsyah.tech.javara.testsupport.PostgresRedisTestSupport;
import com.elsyah.tech.javara.utils.security.PasswordHashService;

@SpringBootTest(properties = {
        "app.name=Integration Portal",
        "app.security.jwt.signing-key=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "app.security.jwt.transport=BEARER",
        "app.security.mfa.recovery-mode=DISABLED",
        "app.security.bootstrap-admin.enabled=false",
        "app.middleware.rate-limit.login.max-requests=1000",
        "app.email.enabled=true",
        "app.email.from-address=notifications@example.com",
        "app.email.public-base-url=http://localhost:8080"
})
@AutoConfigureMockMvc
@Import(EmailVerificationIntegrationTests.TestMailConfiguration.class)
class MfaRecoveryDisabledModeIntegrationTests extends PostgresRedisTestSupport {
    private static final String ADMIN_PASSWORD = "admin-current-password-123";
    private static final String TARGET_PASSWORD = "target-current-password-123";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserMfaMethodRepository userMfaMethodRepository;

    @Autowired
    private MfaRecoveryTokenRepository mfaRecoveryTokenRepository;

    @Autowired
    private AdminMfaRecoveryAuditRepository mfaRecoveryAuditRepository;

    @Autowired
    private MfaChallengeRepository mfaChallengeRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private PasswordHashService passwordHashService;

    @Autowired
    private AuthService authService;

    @Autowired
    private UserRoleService userRoleService;

    @Autowired
    private TenantScopeService tenantScopeService;

    @Autowired
    private EmailVerificationIntegrationTests.RecordingEmailDelivery emailDelivery;

    private final List<UUID> createdUserIds = new ArrayList<>();

    @AfterEach
    void cleanUpUsers() {
        mfaRecoveryAuditRepository.deleteAll(mfaRecoveryAuditRepository.findAll().stream()
                .filter(audit -> createdUserIds.contains(audit.getActorUserId())
                        || createdUserIds.contains(audit.getTargetUserId()))
                .toList());
        for (UUID userId : createdUserIds) {
            mfaRecoveryTokenRepository.deleteByUserId(userId);
            mfaChallengeRepository.deleteByUserId(userId);
            userMfaMethodRepository.deleteByUserId(userId);
            refreshTokenRepository.deleteByUserId(userId);
            userRepository.deleteById(userId);
        }
        createdUserIds.clear();
        emailDelivery.clear();
    }

    @Test
    void disabledModeRejectsBothRecoveryRoutesWithoutChangingTheAccount() throws Exception {
        UserEntity admin = createVerifiedUser(ADMIN_PASSWORD);
        userRoleService.replaceUserRoles(admin.getId(), null, List.of(UserRole.ADMIN.name()));
        UserEntity target = createVerifiedUser(TARGET_PASSWORD);
        var adminLogin = authService.login(new LoginRequest(admin.getEmail(), ADMIN_PASSWORD));
        var targetLogin = authService.login(new LoginRequest(target.getEmail(), TARGET_PASSWORD));
        enableEmailOtp(target);
        int activeRefreshTokens =
                refreshTokenRepository.findByUserIdAndRevokedAtIsNull(target.getId()).size();

        assertTrue(userRepository.hasPermission(
                admin.getId(), "mfa-recovery:manage", tenantScopeService.requireTenantId()));

        postRecoveryRequest(
                "/api/v1/admin/users/{userId}/security/mfa/force-reset",
                target.getId(),
                adminLogin.accessToken(),
                "MFA-SUP-201");
        postRecoveryRequest(
                "/api/v1/admin/users/{userId}/security/mfa/recovery/authorize",
                target.getId(),
                adminLogin.accessToken(),
                "MFA-SUP-202");

        UserEntity unchanged = userRepository.findById(target.getId()).orElseThrow();
        assertFalse(unchanged.isMfaRecoveryRequired());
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
        assertFalse(emailDelivery.has(EmailEventType.MFA_RECOVERY_ADMIN_RESET));
        assertFalse(emailDelivery.has(EmailEventType.MFA_RECOVERY_LINK));
        mockMvc.perform(get("/api/v1/auth/sessions")
                        .header("Authorization", "Bearer " + targetLogin.accessToken()))
                .andExpect(status().isOk());
    }

    private void postRecoveryRequest(
            String path, UUID targetUserId, String accessToken, String supportCaseReference)
            throws Exception {
        mockMvc.perform(post(path, targetUserId)
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "currentPassword":"%s",
                                  "supportCaseReference":"%s"
                                }
                                """.formatted(ADMIN_PASSWORD, supportCaseReference)))
                .andExpect(status().isForbidden());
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

    private void enableEmailOtp(UserEntity user) {
        UserMfaMethodEntity method = new UserMfaMethodEntity();
        method.setId(UUID.randomUUID());
        method.setUserId(user.getId());
        method.setMethod(MfaMethod.EMAIL_OTP);
        method.setEnabled(true);
        method.setPreferred(true);
        method.setCreatedAt(java.time.Instant.now());
        method.setUpdatedAt(java.time.Instant.now());
        userMfaMethodRepository.saveAndFlush(method);
    }
}
