package com.elsyah.tech.javara.service.tenancy;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.elsyah.tech.javara.entity.user.UserEntity;
import com.elsyah.tech.javara.exception.ApiException;
import com.elsyah.tech.javara.middleware.tenancy.TenantIdentityModel;
import com.elsyah.tech.javara.middleware.tenancy.TenantRegistrationPolicy;
import com.elsyah.tech.javara.middleware.tenancy.TenantScopeService;
import com.elsyah.tech.javara.repository.user.UserRepository;
import com.elsyah.tech.javara.request.tenancy.TenantInvitationRequest;
import com.elsyah.tech.javara.response.tenancy.TenantInvitationAcceptanceResponse;
import com.elsyah.tech.javara.response.tenancy.TenantInvitationResponse;
import com.elsyah.tech.javara.service.email.EmailNotificationService;
import com.elsyah.tech.javara.service.user.PasswordPolicyService;
import com.elsyah.tech.javara.service.user.UserRoleService;
import com.elsyah.tech.javara.utils.security.PasswordHashService;

/**
 * Service for managing tenant invitations.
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
public class TenantInvitationService {
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final Duration INVITATION_TTL = Duration.ofDays(7);

    private final JdbcTemplate jdbcTemplate;
    private final UserRepository userRepository;
    private final UserRoleService userRoleService;
    private final TenantScopeService tenantScopeService;
    private final PasswordHashService passwordHashService;
    private final PasswordPolicyService passwordPolicyService;
    private final EmailNotificationService emailNotificationService;
    private final Clock clock;

    public TenantInvitationService(
            JdbcTemplate jdbcTemplate,
            UserRepository userRepository,
            UserRoleService userRoleService,
            TenantScopeService tenantScopeService,
            PasswordHashService passwordHashService,
            PasswordPolicyService passwordPolicyService,
            EmailNotificationService emailNotificationService,
            Clock clock) {
        this.jdbcTemplate = jdbcTemplate;
        this.userRepository = userRepository;
        this.userRoleService = userRoleService;
        this.tenantScopeService = tenantScopeService;
        this.passwordHashService = passwordHashService;
        this.passwordPolicyService = passwordPolicyService;
        this.emailNotificationService = emailNotificationService;
        this.clock = clock;
    }

    @Transactional
    public UUID provisionTenant(
            String tenantKey,
            String displayName,
            TenantIdentityModel identityModel,
            TenantRegistrationPolicy registrationPolicy,
            String administratorEmail) {
        if (!tenantScopeService.isSharedMode()) {
            throw new ApiException(
                    "Tenant provisioning requires app.tenancy.mode=SHARED",
                    HttpStatus.CONFLICT);
        }
        validateTenantKey(tenantKey);
        if (displayName == null || displayName.isBlank() || displayName.length() > 120) {
            throw new ApiException("Tenant name must contain 1 to 120 characters", HttpStatus.BAD_REQUEST);
        }
        if (identityModel == null || registrationPolicy == null) {
            throw new ApiException("Tenant policies are required", HttpStatus.BAD_REQUEST);
        }
        UUID tenantId = UUID.randomUUID();
        try {
            jdbcTemplate.update(
                    """
                    INSERT INTO javara_tenants
                        (id, tenant_key, display_name, identity_model, registration_policy)
                    VALUES (?, ?, ?, ?, ?)
                    """,
                    tenantId,
                    tenantKey,
                    displayName.strip(),
                    identityModel.name(),
                    registrationPolicy.name());
        } catch (DuplicateKeyException exception) {
            throw new ApiException("Tenant key already exists", HttpStatus.CONFLICT);
        }
        createInvitation(
                tenantId,
                administratorEmail,
                "TENANT_ADMIN",
                null);
        return tenantId;
    }

    @Transactional
    public TenantInvitationResponse invite(TenantInvitationRequest request, UUID actorUserId) {
        UUID tenantId = tenantScopeService.requireTenantId();
        return createInvitation(tenantId, request.email(), request.roleKey(), actorUserId);
    }

    @Transactional
    public TenantInvitationAcceptanceResponse accept(String rawToken, String password) {
        if (rawToken == null || rawToken.isBlank() || rawToken.length() > 128
                || password == null || password.isBlank()) {
            throw invalidInvitation();
        }

        Instant now = clock.instant();
        List<InvitationRow> invitations = jdbcTemplate.query(
                """
                SELECT invitation.id,
                       invitation.tenant_id,
                       invitation.email,
                       invitation.role_key,
                       invitation.expires_at,
                       invitation.accepted_at,
                       invitation.revoked_at,
                       tenant.tenant_key,
                       tenant.identity_model
                FROM javara_tenant_invitations invitation
                JOIN javara_tenants tenant ON tenant.id = invitation.tenant_id
                WHERE invitation.token_hash = ?
                FOR UPDATE OF invitation
                """,
                (result, rowNumber) -> new InvitationRow(
                        result.getObject("id", UUID.class),
                        result.getObject("tenant_id", UUID.class),
                        result.getString("email"),
                        result.getString("role_key"),
                        result.getTimestamp("expires_at").toInstant(),
                        result.getTimestamp("accepted_at") == null
                                ? null
                                : result.getTimestamp("accepted_at").toInstant(),
                        result.getTimestamp("revoked_at") == null
                                ? null
                                : result.getTimestamp("revoked_at").toInstant(),
                        result.getString("tenant_key"),
                        TenantIdentityModel.valueOf(result.getString("identity_model"))),
                hashToken(rawToken));
        if (invitations.isEmpty()) {
            throw invalidInvitation();
        }

        InvitationRow invitation = invitations.getFirst();
        if (invitation.acceptedAt() != null
                || invitation.revokedAt() != null
                || !invitation.expiresAt().isAfter(now)
                || !isTenantActive(invitation.tenantId())
                || !isAssignableRole(invitation.roleKey())) {
            throw invalidInvitation();
        }

        UUID identityTenantId = invitation.identityModel() == TenantIdentityModel.TENANT_LOCAL
                ? invitation.tenantId()
                : null;
        var existingUser = userRepository.findByEmailForUpdate(
                invitation.email(), identityTenantId);
        UserEntity user;
        if (existingUser.isPresent()) {
            user = existingUser.get();
            if (!Boolean.TRUE.equals(user.getIsActive())
                    || user.getDeletedAt() != null
                    || !passwordHashService.matches(password, user.getPassword())) {
                throw invalidInvitation();
            }
            if (!user.isEmailVerified()) {
                user.setEmailVerified(true);
                user.setUpdatedAt(now);
                userRepository.saveAndFlush(user);
            }
            if (userRepository.hasActiveMembership(user.getId(), invitation.tenantId())) {
                throw new ApiException(
                        "This account is already a member of the tenant", HttpStatus.CONFLICT);
            }
        } else {
            if (!passwordPolicyService.isPasswordAllowed(password)) {
                throw new ApiException(
                        "Password was rejected by the password policy", HttpStatus.BAD_REQUEST);
            }
            user = new UserEntity();
            user.setId(UUID.randomUUID());
            user.setEmail(invitation.email());
            user.setIdentityTenantId(identityTenantId);
            user.setPassword(passwordHashService.encode(password));
            user.setIsActive(true);
            user.setEmailVerified(true);
            user = userRepository.saveAndFlush(user);
        }

        userRoleService.assignInitialRoles(
                user.getId(), invitation.tenantId(), List.of(invitation.roleKey()));
        int accepted = jdbcTemplate.update(
                """
                UPDATE javara_tenant_invitations
                SET accepted_at = ?
                WHERE id = ?
                  AND accepted_at IS NULL
                  AND revoked_at IS NULL
                  AND expires_at > ?
                """,
                Timestamp.from(now),
                invitation.id(),
                Timestamp.from(now));
        if (accepted != 1) {
            throw invalidInvitation();
        }
        return new TenantInvitationAcceptanceResponse(
                user.getId(),
                user.getEmail(),
                invitation.tenantId(),
                invitation.tenantKey());
    }

    private TenantInvitationResponse createInvitation(
            UUID tenantId, String email, String roleKey, UUID actorUserId) {
        if (!emailNotificationService.isEnabled()) {
            throw new ApiException(
                    "Tenant invitations require email delivery to be enabled",
                    HttpStatus.SERVICE_UNAVAILABLE);
        }
        if (email == null || email.isBlank() || email.length() > 255) {
            throw new ApiException("A valid invitation email is required", HttpStatus.BAD_REQUEST);
        }
        if (!isAssignableRole(roleKey)) {
            throw new ApiException(
                    "Role is not available for tenant assignment", HttpStatus.BAD_REQUEST);
        }
        if (actorUserId != null
                && !"USER".equals(roleKey)
                && !userRepository.hasPermission(actorUserId, "roles:assign", tenantId)) {
            throw new ApiException(
                    "Assigning this role requires roles:assign permission", HttpStatus.FORBIDDEN);
        }

        String identityModel = jdbcTemplate.queryForObject(
                "SELECT identity_model FROM javara_tenants "
                        + "WHERE id = ? AND status = 'ACTIVE'",
                String.class,
                tenantId);
        if (identityModel == null) {
            throw new ApiException("Tenant not found", HttpStatus.NOT_FOUND);
        }
        UUID identityTenantId = TenantIdentityModel.TENANT_LOCAL.name().equals(identityModel)
                ? tenantId
                : null;
        userRepository.findByEmailForUpdate(email, identityTenantId)
                .filter(user -> userRepository.hasActiveMembership(user.getId(), tenantId))
                .ifPresent(user -> {
                    throw new ApiException(
                            "This account is already a member of the tenant", HttpStatus.CONFLICT);
                });

        Instant now = clock.instant();
        jdbcTemplate.update(
                """
                UPDATE javara_tenant_invitations
                SET revoked_at = ?
                WHERE tenant_id = ?
                  AND email = ?
                  AND accepted_at IS NULL
                  AND revoked_at IS NULL
                """,
                Timestamp.from(now),
                tenantId,
                email);

        String rawToken = newToken();
        UUID invitationId = UUID.randomUUID();
        Instant expiresAt = now.plus(INVITATION_TTL);
        jdbcTemplate.update(
                """
                INSERT INTO javara_tenant_invitations
                    (id, tenant_id, email, token_hash, invited_by, expires_at, role_key)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """,
                invitationId,
                tenantId,
                email,
                hashToken(rawToken),
                actorUserId,
                Timestamp.from(expiresAt),
                roleKey);
        String tenantName = jdbcTemplate.queryForObject(
                "SELECT display_name FROM javara_tenants WHERE id = ?",
                String.class,
                tenantId);
        emailNotificationService.tenantInvitation(
                email, tenantName, roleKey, rawToken, INVITATION_TTL);
        return new TenantInvitationResponse(invitationId, email, roleKey, expiresAt);
    }

    private boolean isAssignableRole(String roleKey) {
        if (roleKey == null || roleKey.isBlank()) {
            return false;
        }
        Boolean assignable = jdbcTemplate.queryForObject(
                """
                SELECT EXISTS (
                    SELECT 1
                    FROM javara_user_roles role
                    WHERE role.role_key = ?
                      AND role.active = TRUE
                      AND NOT EXISTS (
                          SELECT 1
                          FROM javara_user_role_details detail
                          WHERE detail.role_id = role.id
                            AND detail.permission_key NOT IN (
                                'auth:self', 'users:read', 'users:manage', 'roles:assign'))
                )
                """,
                Boolean.class,
                roleKey);
        return Boolean.TRUE.equals(assignable);
    }

    private boolean isTenantActive(UUID tenantId) {
        Boolean active = jdbcTemplate.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM javara_tenants WHERE id = ? AND status = 'ACTIVE')",
                Boolean.class,
                tenantId);
        return Boolean.TRUE.equals(active);
    }

    private static void validateTenantKey(String tenantKey) {
        if (tenantKey == null || !tenantKey.matches("[a-z0-9][a-z0-9_-]{0,63}")) {
            throw new ApiException(
                    "Tenant key must use lowercase letters, digits, hyphens, or underscores",
                    HttpStatus.BAD_REQUEST);
        }
    }

    private static ApiException invalidInvitation() {
        return new ApiException(
                "Invitation is invalid, expired, revoked, or the credentials are incorrect",
                HttpStatus.BAD_REQUEST);
    }

    private static String newToken() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String hashToken(String rawToken) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    private record InvitationRow(
            UUID id,
            UUID tenantId,
            String email,
            String roleKey,
            Instant expiresAt,
            Instant acceptedAt,
            Instant revokedAt,
            String tenantKey,
            TenantIdentityModel identityModel) {}
}
