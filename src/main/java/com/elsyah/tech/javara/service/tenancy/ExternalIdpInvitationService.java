package com.elsyah.tech.javara.service.tenancy;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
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
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.elsyah.tech.javara.entity.user.AuthenticationSource;
import com.elsyah.tech.javara.exception.ApiException;
import com.elsyah.tech.javara.middleware.security.ExternalIdpProperties;
import com.elsyah.tech.javara.middleware.security.ExternalIdpProperties.Provider;
import com.elsyah.tech.javara.middleware.tenancy.TenantIdentityModel;
import com.elsyah.tech.javara.middleware.tenancy.TenantRegistrationPolicy;
import com.elsyah.tech.javara.middleware.tenancy.TenantScopeService;
import com.elsyah.tech.javara.repository.user.UserRepository;
import com.elsyah.tech.javara.request.tenancy.ExternalIdpInvitationRequest;
import com.elsyah.tech.javara.response.tenancy.ExternalIdpRecoveryInvitationResponse;
import com.elsyah.tech.javara.response.tenancy.TenantInvitationAcceptanceResponse;
import com.elsyah.tech.javara.response.tenancy.TenantInvitationResponse;
import com.elsyah.tech.javara.service.email.EmailNotificationService;
import com.elsyah.tech.javara.service.user.ExternalIdentityService;

/**
 * Service for managing invitations through external identity providers.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-29
 * @contact: https://www.linkedin.com/in/elmansyah
 */
@Service
@ConditionalOnProperty(
        prefix = "app.security.external-idp",
        name = "enabled",
        havingValue = "true")
public class ExternalIdpInvitationService {
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final Duration INVITATION_TTL = Duration.ofHours(24);

    private final JdbcTemplate jdbcTemplate;
    private final UserRepository userRepository;
    private final TenantScopeService tenantScopeService;
    private final EmailNotificationService emailNotificationService;
    private final ExternalIdpProperties properties;
    private final ExternalIdentityService externalIdentityService;
    private final Clock clock;

    public ExternalIdpInvitationService(
            JdbcTemplate jdbcTemplate,
            UserRepository userRepository,
            TenantScopeService tenantScopeService,
            EmailNotificationService emailNotificationService,
            ExternalIdpProperties properties,
            ExternalIdentityService externalIdentityService,
            Clock clock) {
        this.jdbcTemplate = jdbcTemplate;
        this.userRepository = userRepository;
        this.tenantScopeService = tenantScopeService;
        this.emailNotificationService = emailNotificationService;
        this.properties = properties;
        this.externalIdentityService = externalIdentityService;
        this.clock = clock;
    }

    @Transactional
    public TenantInvitationResponse create(
            ExternalIdpInvitationRequest request, UUID actorUserId) {
        Provider provider = requireInvitationProvider(request.issuerUri());
        UUID tenantId = tenantScopeService.requireTenantId();
        if (!isAssignableRole(request.roleKey())) {
            throw new ApiException(
                    "Role is not available for tenant assignment", HttpStatus.BAD_REQUEST);
        }
        if (!"USER".equals(request.roleKey())
                && !userRepository.hasPermission(actorUserId, "roles:assign", tenantId)) {
            throw new ApiException(
                    "Assigning this role requires roles:assign permission",
                    HttpStatus.FORBIDDEN);
        }
        return createInvitation(
                tenantId,
                request.email(),
                request.roleKey(),
                provider,
                request.targetUserId(),
                actorUserId);
    }

    @Transactional
    public ExternalIdpRecoveryInvitationResponse createRecoveryInvitation(
            UUID userId, String issuerUri, UUID actorUserId) {
        Provider provider = requireInvitationProvider(issuerUri);
        UUID tenantId = tenantScopeService.requireTenantId();
        if (!emailNotificationService.isEnabled()) {
            throw new ApiException(
                    "External IdP recovery requires email delivery to be enabled",
                    HttpStatus.SERVICE_UNAVAILABLE);
        }

        UUID identityTenantId = tenantScopeService.identityTenantId(tenantId);
        var target = userRepository.findByIdForUpdate(userId)
                .filter(user -> Boolean.TRUE.equals(user.getIsActive())
                        && user.getDeletedAt() == null
                        && java.util.Objects.equals(
                                user.getIdentityTenantId(), identityTenantId))
                .orElseThrow(() -> new ApiException(
                        "Recovery target is not an eligible account", HttpStatus.CONFLICT));
        if (!userRepository.hasActiveMembership(userId, tenantId)
                || target.getAuthenticationSource() != AuthenticationSource.EXTERNAL
                || externalIdentityService.hasActiveIdentityLink(userId, identityTenantId)) {
            throw new ApiException(
                    "Recovery requires an active external account with no active identity link",
                    HttpStatus.CONFLICT);
        }
        if (identityTenantId == null
                && tenantScopeService.isSharedMode()
                && !externalIdentityService.isPlatformAdministrator(actorUserId)) {
            throw new ApiException(
                    "Recovering a global identity in SHARED mode requires platform administration",
                    HttpStatus.FORBIDDEN);
        }

        IssuedInvitation invitation = issueInvitation(
                tenantId,
                target.getEmail(),
                "USER",
                provider,
                userId,
                actorUserId,
                true);
        emailNotificationService.externalIdentityRecoveryInvitation(
                invitation.email(),
                invitation.tenantName(),
                invitation.rawToken(),
                INVITATION_TTL);
        return new ExternalIdpRecoveryInvitationResponse(
                invitation.id(), invitation.email(), invitation.expiresAt());
    }

    @Transactional
    public UUID provisionTenant(
            String tenantKey,
            String displayName,
            TenantIdentityModel identityModel,
            TenantRegistrationPolicy registrationPolicy,
            String administratorEmail,
            String issuerUri) {
        if (!tenantScopeService.isSharedMode()) {
            throw new ApiException(
                    "Tenant provisioning requires app.tenancy.mode=SHARED",
                    HttpStatus.CONFLICT);
        }
        validateTenant(tenantKey, displayName, identityModel, registrationPolicy);
        Provider provider = requireInvitationProvider(issuerUri);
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
                provider,
                null,
                null);
        return tenantId;
    }

    private TenantInvitationResponse createInvitation(
            UUID tenantId,
            String emailAddress,
            String roleKey,
            Provider provider,
            UUID targetUserId,
            UUID actorUserId) {
        if (!emailNotificationService.isEnabled()) {
            throw new ApiException(
                    "External IdP invitations require email delivery to be enabled",
                    HttpStatus.SERVICE_UNAVAILABLE);
        }
        if (!isAssignableRole(roleKey)) {
            throw new ApiException(
                    "Role is not available for tenant assignment", HttpStatus.BAD_REQUEST);
        }
        if (emailAddress == null || emailAddress.isBlank()
                || emailAddress.length() > 255
                || !emailAddress.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            throw new ApiException("A valid invitation email is required", HttpStatus.BAD_REQUEST);
        }
        String email = emailAddress.strip();
        UUID identityTenantId = tenantScopeService.identityTenantId(tenantId);
        if (targetUserId == null) {
            if (userRepository.existsByEmailInIdentityScope(email, identityTenantId)) {
                throw new ApiException(
                        "Email belongs to an existing account; specify its user id to link it explicitly",
                        HttpStatus.CONFLICT);
            }
        } else {
            var target = userRepository.findByIdForUpdate(targetUserId)
                    .filter(user -> Boolean.TRUE.equals(user.getIsActive())
                            && user.getDeletedAt() == null
                            && user.getEmail().equalsIgnoreCase(email)
                            && java.util.Objects.equals(
                                    user.getIdentityTenantId(), identityTenantId))
                    .orElseThrow(() -> new ApiException(
                            "Invitation target is not an eligible account",
                            HttpStatus.CONFLICT));
            if (userRepository.hasActiveMembership(target.getId(), tenantId)) {
                throw new ApiException(
                        "Invitation target is already an active tenant member",
                        HttpStatus.CONFLICT);
            }
        }

        IssuedInvitation invitation = issueInvitation(
                tenantId, email, roleKey, provider, targetUserId, actorUserId, false);
        emailNotificationService.externalIdentityInvitation(
                invitation.email(),
                invitation.tenantName(),
                invitation.roleKey(),
                invitation.rawToken(),
                INVITATION_TTL);
        return new TenantInvitationResponse(
                invitation.id(), invitation.email(), invitation.roleKey(), invitation.expiresAt());
    }

    private IssuedInvitation issueInvitation(
            UUID tenantId,
            String email,
            String roleKey,
            Provider provider,
            UUID targetUserId,
            UUID actorUserId,
            boolean identityRecovery) {
        Instant now = clock.instant();
        jdbcTemplate.update(
                """
                UPDATE javara_tenant_invitations
                SET revoked_at = ?
                WHERE tenant_id = ?
                  AND lower(email) = lower(?)
                  AND external_issuer_uri = ?
                  AND accepted_at IS NULL
                  AND revoked_at IS NULL
                """,
                java.sql.Timestamp.from(now),
                tenantId,
                email,
                provider.issuerUri());

        String token = newToken();
        Instant expiresAt = now.plus(INVITATION_TTL);
        UUID invitationId = UUID.randomUUID();
        try {
            jdbcTemplate.update(
                    """
                    INSERT INTO javara_tenant_invitations
                        (id, tenant_id, email, token_hash, invited_by, expires_at,
                         role_key, external_issuer_uri, target_user_id, identity_recovery)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    invitationId,
                    tenantId,
                    email,
                    hashToken(token),
                    actorUserId,
                    java.sql.Timestamp.from(expiresAt),
                    roleKey,
                    provider.issuerUri(),
                    targetUserId,
                    identityRecovery);
        } catch (DuplicateKeyException exception) {
            throw new ApiException("Invitation could not be created", HttpStatus.CONFLICT);
        }
        String tenantName = jdbcTemplate.queryForObject(
                "SELECT display_name FROM javara_tenants WHERE id = ? AND status = 'ACTIVE'",
                String.class,
                tenantId);
        return new IssuedInvitation(
                invitationId, email, roleKey, expiresAt, token, tenantName);
    }

    @Transactional
    public TenantInvitationAcceptanceResponse accept(String rawToken, Jwt jwt) {
        if (rawToken == null || rawToken.isBlank() || rawToken.length() > 128 || jwt == null) {
            throw invalidInvitation();
        }
        String issuer = jwt.getIssuer() == null ? null : jwt.getIssuer().toString();
        Provider provider = requireInvitationProvider(issuer);
        String subject = jwt.getSubject();
        Object rawEmail = jwt.getClaims().get(provider.emailClaim());
        Object rawEmailVerified = jwt.getClaims().get(provider.emailVerifiedClaim());
        if (!(rawEmail instanceof String email)
                || !Boolean.TRUE.equals(rawEmailVerified)
                || subject == null
                || subject.isBlank()) {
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
                       invitation.invited_by,
                       invitation.target_user_id,
                       invitation.identity_recovery,
                       tenant.tenant_key
                FROM javara_tenant_invitations invitation
                JOIN javara_tenants tenant ON tenant.id = invitation.tenant_id
                WHERE invitation.token_hash = ?
                  AND invitation.external_issuer_uri = ?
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
                        result.getObject("invited_by", UUID.class),
                        result.getObject("target_user_id", UUID.class),
                        result.getBoolean("identity_recovery"),
                        result.getString("tenant_key")),
                hashToken(rawToken),
                issuer);
        if (invitations.isEmpty()) {
            throw invalidInvitation();
        }

        InvitationRow invitation = invitations.getFirst();
        if (invitation.acceptedAt() != null
                || invitation.revokedAt() != null
                || !invitation.expiresAt().isAfter(now)
                || !invitation.email().equalsIgnoreCase(email.strip())
                || !isTenantActive(invitation.tenantId())
                || !isAssignableRole(invitation.roleKey())) {
            throw invalidInvitation();
        }

        UUID userId = externalIdentityService.acceptInvitation(
                issuer,
                subject,
                email.strip(),
                invitation.roleKey(),
                invitation.tenantId(),
                invitation.targetUserId(),
                invitation.invitedBy(),
                invitation.identityRecovery());
        int accepted = jdbcTemplate.update(
                """
                UPDATE javara_tenant_invitations
                SET accepted_at = ?
                WHERE id = ?
                  AND accepted_at IS NULL
                  AND revoked_at IS NULL
                  AND expires_at > ?
                """,
                java.sql.Timestamp.from(now),
                invitation.id(),
                java.sql.Timestamp.from(now));
        if (accepted != 1) {
            throw invalidInvitation();
        }
        return new TenantInvitationAcceptanceResponse(
                userId,
                email.strip(),
                invitation.tenantId(),
                invitation.tenantKey());
    }

    private Provider requireInvitationProvider(String issuer) {
        Provider provider = properties.providerOrNull(issuer);
        if (provider == null
                || provider.provisioningMode()
                        != ExternalIdpProperties.ProvisioningMode.INVITATION) {
            throw new ApiException(
                    "The external identity provider is not configured for invitation provisioning",
                    HttpStatus.FORBIDDEN);
        }
        return provider;
    }

    private boolean isAssignableRole(String roleKey) {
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

    private static void validateTenant(
            String tenantKey,
            String displayName,
            TenantIdentityModel identityModel,
            TenantRegistrationPolicy registrationPolicy) {
        if (tenantKey == null || !tenantKey.matches("[a-z0-9][a-z0-9_-]{0,63}")) {
            throw new ApiException(
                    "Tenant key must use lowercase letters, digits, hyphens, or underscores",
                    HttpStatus.BAD_REQUEST);
        }
        if (displayName == null || displayName.isBlank() || displayName.length() > 120) {
            throw new ApiException(
                    "Tenant name must contain 1 to 120 characters", HttpStatus.BAD_REQUEST);
        }
        if (identityModel == null || registrationPolicy == null) {
            throw new ApiException("Tenant policies are required", HttpStatus.BAD_REQUEST);
        }
    }

    private static ApiException invalidInvitation() {
        return new ApiException(
                "Invitation is invalid, expired, revoked, or does not match the authenticated identity",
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
            UUID invitedBy,
            UUID targetUserId,
            boolean identityRecovery,
            String tenantKey) {}

    private record IssuedInvitation(
            UUID id,
            String email,
            String roleKey,
            Instant expiresAt,
            String rawToken,
            String tenantName) {}
}
