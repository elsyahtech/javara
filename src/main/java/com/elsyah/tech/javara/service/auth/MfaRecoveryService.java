package com.elsyah.tech.javara.service.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.elsyah.tech.javara.entity.auth.AdminMfaRecoveryAuditEntity;
import com.elsyah.tech.javara.entity.auth.MfaRecoveryTokenEntity;
import com.elsyah.tech.javara.entity.user.AuthenticationSource;
import com.elsyah.tech.javara.entity.user.UserEntity;
import com.elsyah.tech.javara.middleware.security.MfaProperties;
import com.elsyah.tech.javara.middleware.tenancy.TenantScopeService;
import com.elsyah.tech.javara.repository.auth.AdminMfaRecoveryAuditRepository;
import com.elsyah.tech.javara.repository.auth.MfaRecoveryTokenRepository;
import com.elsyah.tech.javara.repository.user.UserRepository;
import com.elsyah.tech.javara.service.common.ServiceResult;
import com.elsyah.tech.javara.service.email.EmailNotificationService;
import com.elsyah.tech.javara.utils.security.PasswordHashService;

@Service
@ConditionalOnProperty(
        prefix = "app.features",
        name = "auth-api",
        havingValue = "true",
        matchIfMissing = true)
public class MfaRecoveryService {
    private static final String MANAGE_PERMISSION = "mfa-recovery:manage";
    private static final Duration LINK_TTL = Duration.ofMinutes(15);
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final MfaProperties properties;
    private final UserRepository userRepository;
    private final MfaRecoveryTokenRepository tokenRepository;
    private final AdminMfaRecoveryAuditRepository auditRepository;
    private final MfaService mfaService;
    private final SessionRevocationService sessionRevocationService;
    private final PasswordHashService passwordHashService;
    private final EmailNotificationService emailNotificationService;
    private final TenantScopeService tenantScopeService;
    private final Clock clock;

    public MfaRecoveryService(
            MfaProperties properties,
            UserRepository userRepository,
            MfaRecoveryTokenRepository tokenRepository,
            AdminMfaRecoveryAuditRepository auditRepository,
            MfaService mfaService,
            SessionRevocationService sessionRevocationService,
            PasswordHashService passwordHashService,
            EmailNotificationService emailNotificationService,
            TenantScopeService tenantScopeService,
            Clock clock) {
        this.properties = properties;
        this.userRepository = userRepository;
        this.tokenRepository = tokenRepository;
        this.auditRepository = auditRepository;
        this.mfaService = mfaService;
        this.sessionRevocationService = sessionRevocationService;
        this.passwordHashService = passwordHashService;
        this.emailNotificationService = emailNotificationService;
        this.tenantScopeService = tenantScopeService;
        this.clock = clock;
    }

    @Transactional
    public ServiceResult<Void> adminReset(
            UUID actorUserId,
            UUID targetUserId,
            String currentPassword,
            String supportCaseReference) {
        if (!properties.recoveryMode().allowsAdminAssistedRecovery()) {
            return failure(HttpStatus.FORBIDDEN, "Admin-assisted MFA recovery is disabled");
        }
        ServiceResult<LockedUsers> locked = lockAdminAndTarget(
                actorUserId, targetUserId, currentPassword);
        if (locked.isError()) {
            return failure(locked.status(), locked.message());
        }

        UserEntity target = locked.data().target();
        if (!isRecoverableTarget(target)) {
            return failure(HttpStatus.CONFLICT, "MFA recovery is unavailable for this account");
        }
        ServiceResult<Void> reset = mfaService.resetForRecovery(targetUserId);
        if (reset.isError()) {
            return reset;
        }

        tokenRepository.deleteByUserId(targetUserId);
        audit(actorUserId, targetUserId, "ADMIN_RESET", supportCaseReference);
        String message = "MFA factors were reset; MFA reenrollment is required";
        if (target.isEmailVerified()) {
            emailNotificationService.mfaRecoveryAdminResetNotice(target.getEmail());
        } else {
            message += ". No verified email address is available; notify the user through "
                    + "the verified support channel";
        }
        return new ServiceResult<>(null, HttpStatus.ACCEPTED, message);
    }

    @Transactional
    public ServiceResult<Void> authorizeEmailRecovery(
            UUID actorUserId,
            UUID targetUserId,
            String currentPassword,
            String supportCaseReference) {
        if (!properties.recoveryMode().allowsEmailLinkRecovery()) {
            return failure(HttpStatus.FORBIDDEN, "Email-link MFA recovery is disabled");
        }
        ServiceResult<LockedUsers> locked = lockAdminAndTarget(
                actorUserId, targetUserId, currentPassword);
        if (locked.isError()) {
            return failure(locked.status(), locked.message());
        }

        UserEntity target = locked.data().target();
        if (!isRecoverableTarget(target) || !target.isEmailVerified()) {
            return failure(
                    HttpStatus.CONFLICT,
                    "MFA recovery requires an active local account with a verified email");
        }
        if (target.isMfaRecoveryRequired()) {
            return failure(HttpStatus.CONFLICT, "MFA recovery is already pending");
        }
        if (!emailNotificationService.isEnabled()) {
            return failure(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Recovery email delivery is unavailable; the account was not changed");
        }

        Instant now = clock.instant();
        String rawToken = newToken();
        tokenRepository.deleteByUserId(targetUserId);
        MfaRecoveryTokenEntity token = new MfaRecoveryTokenEntity();
        token.setId(UUID.randomUUID());
        token.setUserId(targetUserId);
        token.setAuthorizedBy(actorUserId);
        token.setTokenHash(hash(rawToken));
        token.setSupportCaseReference(supportCaseReference.trim());
        token.setCreatedAt(now);
        token.setExpiresAt(now.plus(LINK_TTL));
        tokenRepository.save(token);
        sessionRevocationService.revokeAllForUser(targetUserId, now);
        audit(actorUserId, targetUserId, "EMAIL_LINK_AUTHORIZED", supportCaseReference);
        emailNotificationService.mfaRecoveryLink(target.getEmail(), rawToken, LINK_TTL);
        return new ServiceResult<>(
                null,
                HttpStatus.ACCEPTED,
                "A one-time MFA recovery link was sent to the verified email address");
    }

    @Transactional
    public ServiceResult<Void> completeEmailRecovery(String rawToken) {
        if (!properties.recoveryMode().allowsEmailLinkRecovery()) {
            return invalidRecoveryLink();
        }
        if (rawToken == null || !rawToken.matches("[A-Za-z0-9_-]{43}")) {
            return invalidRecoveryLink();
        }
        String tokenHash = hash(rawToken);
        Optional<MfaRecoveryTokenEntity> candidate = tokenRepository.findByTokenHash(tokenHash);
        if (candidate.isEmpty()) {
            return invalidRecoveryLink();
        }
        Optional<UserEntity> optionalUser =
                userRepository.findByIdForUpdate(candidate.get().getUserId());
        if (optionalUser.isEmpty()) {
            return invalidRecoveryLink();
        }
        Optional<MfaRecoveryTokenEntity> lockedToken =
                tokenRepository.findByTokenHashForUpdate(tokenHash);
        if (lockedToken.isEmpty()) {
            return invalidRecoveryLink();
        }

        Instant now = clock.instant();
        MfaRecoveryTokenEntity token = lockedToken.get();
        UserEntity user = optionalUser.get();
        if (token.getConsumedAt() != null
                || !token.getExpiresAt().isAfter(now)
                || !isRecoverableTarget(user)
                || !user.isEmailVerified()
                || user.isMfaRecoveryRequired()) {
            return invalidRecoveryLink();
        }
        ServiceResult<Void> reset = mfaService.resetForRecovery(user.getId());
        if (reset.isError()) {
            return invalidRecoveryLink();
        }
        token.setConsumedAt(now);
        audit(user.getId(), user.getId(), "EMAIL_LINK_COMPLETED",
                token.getSupportCaseReference());
        emailNotificationService.mfaRecoveryCompletedNotice(user.getEmail());
        return new ServiceResult<>(
                null,
                HttpStatus.OK,
                "MFA factors were reset; MFA reenrollment is required");
    }

    private ServiceResult<LockedUsers> lockAdminAndTarget(
            UUID actorUserId, UUID targetUserId, String currentPassword) {
        if (tenantScopeService.isSharedMode()) {
            return new ServiceResult<>(
                    null,
                    HttpStatus.FORBIDDEN,
                    "Tenant administrators cannot recover a global account's MFA");
        }
        UUID tenantId = tenantScopeService.requireTenantId();
        List<UUID> lockOrder = actorUserId.equals(targetUserId)
                ? List.of(actorUserId)
                : List.of(actorUserId, targetUserId).stream().sorted().toList();
        UserEntity actor = null;
        UserEntity target = null;
        for (UUID id : lockOrder) {
            Optional<UserEntity> locked =
                    userRepository.findMemberByIdForUpdate(id, tenantId);
            if (locked.isEmpty()) {
                if (id.equals(actorUserId)) {
                    return new ServiceResult<>(
                            null, HttpStatus.UNAUTHORIZED, "Authentication is required");
                }
                return new ServiceResult<>(null, HttpStatus.NOT_FOUND, "User not found");
            }
            if (id.equals(actorUserId)) {
                actor = locked.get();
            }
            if (id.equals(targetUserId)) {
                target = locked.get();
            }
        }
        if (actor == null
                || !Boolean.TRUE.equals(actor.getIsActive())
                || actor.getAuthenticationSource() != AuthenticationSource.LOCAL
                || !userRepository.hasPermission(actorUserId, MANAGE_PERMISSION, tenantId)
                || !passwordHashService.matches(currentPassword, actor.getPassword())) {
            return new ServiceResult<>(
                    null, HttpStatus.UNAUTHORIZED, "Authentication is required");
        }
        return new ServiceResult<>(new LockedUsers(actor, target), HttpStatus.OK, "Authorized");
    }

    private boolean isRecoverableTarget(UserEntity user) {
        return Boolean.TRUE.equals(user.getIsActive())
                && user.getAuthenticationSource() == AuthenticationSource.LOCAL;
    }

    private void audit(
            UUID actorUserId,
            UUID targetUserId,
            String action,
            String supportCaseReference) {
        AdminMfaRecoveryAuditEntity audit = new AdminMfaRecoveryAuditEntity();
        audit.setId(UUID.randomUUID());
        audit.setActorUserId(actorUserId);
        audit.setTargetUserId(targetUserId);
        audit.setAction(action);
        audit.setSupportCaseReference(supportCaseReference.trim());
        audit.setCreatedAt(clock.instant());
        auditRepository.save(audit);
    }

    private static ServiceResult<Void> invalidRecoveryLink() {
        return failure(HttpStatus.BAD_REQUEST, "Invalid or expired MFA recovery link");
    }

    private static String newToken() {
        byte[] random = new byte[32];
        SECURE_RANDOM.nextBytes(random);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(random);
    }

    private static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (java.security.NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    private static <T> ServiceResult<T> failure(HttpStatus status, String message) {
        return new ServiceResult<>(null, status, message);
    }

    private record LockedUsers(UserEntity actor, UserEntity target) {}
}
