package com.elsyah.tech.javara.service.user;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.elsyah.tech.javara.entity.user.AuthenticationSource;
import com.elsyah.tech.javara.entity.user.UserEntity;
import com.elsyah.tech.javara.exception.ApiException;
import com.elsyah.tech.javara.middleware.security.ExternalIdpProperties;
import com.elsyah.tech.javara.middleware.security.ExternalIdpProperties.Provider;
import com.elsyah.tech.javara.middleware.tenancy.TenantScopeService;
import com.elsyah.tech.javara.repository.user.UserRepository;
import com.elsyah.tech.javara.response.user.ExternalIdentityLinkResponse;

/**
 * Service for managing external identities.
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
public class ExternalIdentityService {
    private final JdbcTemplate jdbcTemplate;
    private final UserRepository userRepository;
    private final UserRoleService userRoleService;
    private final RoleAuditService roleAuditService;
    private final TenantScopeService tenantScopeService;
    private final ExternalIdpProperties properties;

    public ExternalIdentityService(
            JdbcTemplate jdbcTemplate,
            UserRepository userRepository,
            UserRoleService userRoleService,
            RoleAuditService roleAuditService,
            TenantScopeService tenantScopeService,
            ExternalIdpProperties properties) {
        this.jdbcTemplate = jdbcTemplate;
        this.userRepository = userRepository;
        this.userRoleService = userRoleService;
        this.roleAuditService = roleAuditService;
        this.tenantScopeService = tenantScopeService;
        this.properties = properties;
    }

    @Transactional(readOnly = true)
    public UUID resolveUserId(String issuer, String subject) {
        UUID tenantId = tenantScopeService.requireTenantId();
        UUID identityTenantId = tenantScopeService.identityTenantId();
        List<UUID> userIds = jdbcTemplate.queryForList(
                """
                SELECT identity.user_id
                FROM javara_external_identities identity
                JOIN javara_users user_record ON user_record.id = identity.user_id
                WHERE identity.issuer_uri = ?
                  AND identity.subject = ?
                  AND identity.tenant_id IS NOT DISTINCT FROM ?
                  AND identity.revoked_at IS NULL
                  AND user_record.is_active = TRUE
                  AND user_record.deleted_at IS NULL
                  AND user_record.authentication_source = 'EXTERNAL'
                """,
                UUID.class,
                issuer,
                subject,
                identityTenantId);
        if (userIds.size() != 1
                || userRepository.findMemberById(userIds.getFirst(), tenantId).isEmpty()) {
            throw new BadCredentialsException("External identity is not provisioned for this tenant");
        }
        return userIds.getFirst();
    }

    @Transactional
    public UUID provision(
            String issuer,
            String subject,
            String email,
            List<String> roleKeys,
            UUID actorUserId) {
        Provider provider = requireAdminProvisioning(issuer);
        validateIdentity(issuer, subject);
        String normalizedEmail = email == null ? null : email.strip();
        if (normalizedEmail == null
                || !normalizedEmail.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            throw new ApiException("A valid email address is required", HttpStatus.BAD_REQUEST);
        }

        UUID tenantId = tenantScopeService.requireTenantId();
        UUID identityTenantId = tenantScopeService.identityTenantId();
        if (userRepository.existsByEmailInIdentityScope(normalizedEmail, identityTenantId)) {
            throw new ApiException(
                    "Email already belongs to an account; link that account explicitly by user id",
                    HttpStatus.CONFLICT);
        }
        requireRoleAssignmentPermission(roleKeys, actorUserId, tenantId);

        UserEntity user = new UserEntity();
        user.setId(UUID.randomUUID());
        user.setEmail(normalizedEmail);
        user.setIdentityTenantId(identityTenantId);
        user.setAuthenticationSource(AuthenticationSource.EXTERNAL);
        user.setPassword(null);
        user.setIsActive(true);
        user.setEmailVerified(false);
        UserEntity createdUser = userRepository.saveAndFlush(user);

        userRoleService.assignInitialRoles(
                createdUser.getId(),
                tenantId,
                roleKeys == null ? List.of() : roleKeys,
                actorUserId);
        insertIdentity(provider, issuer, subject, identityTenantId, createdUser.getId(), actorUserId);
        return createdUser.getId();
    }

    @Transactional
    public UUID acceptInvitation(
            String issuer,
            String subject,
            String email,
            String roleKey,
            UUID tenantId,
            UUID targetUserId,
            UUID invitedBy,
            boolean identityRecovery) {
        Provider provider = requireProvider(issuer);
        if (provider.provisioningMode()
                != ExternalIdpProperties.ProvisioningMode.INVITATION) {
            throw new ApiException(
                    "This identity provider does not allow invitation provisioning",
                    HttpStatus.CONFLICT);
        }
        validateIdentity(issuer, subject);
        UUID identityTenantId = tenantScopeService.identityTenantId(tenantId);
        String normalizedEmail = email.strip();

        UserEntity user;
        if (targetUserId == null) {
            if (identityRecovery) {
                throw new ApiException(
                        "Identity recovery must target an existing account",
                        HttpStatus.CONFLICT);
            }
            if (userRepository.existsByEmailInIdentityScope(normalizedEmail, identityTenantId)) {
                throw new ApiException(
                        "Invitation targets an existing account; an administrator must explicitly link it",
                        HttpStatus.CONFLICT);
            }
            user = new UserEntity();
            user.setId(UUID.randomUUID());
            user.setEmail(normalizedEmail);
            user.setIdentityTenantId(identityTenantId);
            user.setAuthenticationSource(AuthenticationSource.EXTERNAL);
            user.setPassword(null);
            user.setIsActive(true);
            user.setEmailVerified(true);
            user = userRepository.saveAndFlush(user);
        } else {
            user = userRepository.findByIdForUpdate(targetUserId)
                    .filter(existing -> Boolean.TRUE.equals(existing.getIsActive())
                            && existing.getDeletedAt() == null
                            && existing.getEmail().equalsIgnoreCase(normalizedEmail)
                            && java.util.Objects.equals(
                                    existing.getIdentityTenantId(), identityTenantId))
                    .orElseThrow(() -> new ApiException(
                            "Invitation target is not an eligible account",
                            HttpStatus.CONFLICT));
            boolean activeMember = userRepository.hasActiveMembership(user.getId(), tenantId);
            if (identityRecovery) {
                if (!activeMember
                        || user.getAuthenticationSource() != AuthenticationSource.EXTERNAL
                        || hasActiveIdentityLink(user.getId(), identityTenantId)) {
                    throw new ApiException(
                            "Identity recovery requires an active external account with no active identity link",
                            HttpStatus.CONFLICT);
                }
                if (identityTenantId == null
                        && tenantScopeService.isSharedMode()
                        && !isPlatformAdministrator(invitedBy)) {
                    throw new ApiException(
                            "Recovering a global identity in SHARED mode requires platform administration",
                            HttpStatus.FORBIDDEN);
                }
            } else if (activeMember) {
                throw new ApiException(
                        "Invitation target is already an active tenant member",
                        HttpStatus.CONFLICT);
            }
            user.setAuthenticationSource(AuthenticationSource.EXTERNAL);
            user.setPassword(null);
            user.setPasswordResetRequired(false);
            user.setPasswordResetSupportRequired(false);
            user.setEmailVerified(true);
            userRepository.saveAndFlush(user);
        }

        if (!identityRecovery) {
            userRoleService.assignInitialRoles(user.getId(), tenantId, List.of(roleKey), invitedBy);
        }
        insertIdentity(
                provider, issuer, subject, identityTenantId, user.getId(), invitedBy, tenantId);
        return user.getId();
    }

    @Transactional
    public void link(
            UUID userId,
            String issuer,
            String subject,
            UUID actorUserId) {
        Provider provider = requireAdminProvisioning(issuer);
        validateIdentity(issuer, subject);
        UUID tenantId = tenantScopeService.requireTenantId();
        UUID identityTenantId = tenantScopeService.identityTenantId();
        UserEntity user = userRepository.findMemberByIdForUpdate(userId, tenantId)
                .orElseThrow(() -> new ApiException(
                        "Active tenant user was not found", HttpStatus.NOT_FOUND));
        if (!java.util.Objects.equals(user.getIdentityTenantId(), identityTenantId)) {
            throw new ApiException(
                    "User identity scope does not match the selected tenant",
                    HttpStatus.CONFLICT);
        }
        if (identityTenantId == null
                && tenantScopeService.isSharedMode()
                && !isPlatformAdministrator(actorUserId)) {
            throw new ApiException(
                    "Linking a global identity in SHARED mode requires platform administration",
                    HttpStatus.FORBIDDEN);
        }

        user.setAuthenticationSource(AuthenticationSource.EXTERNAL);
        user.setPassword(null);
        user.setPasswordResetRequired(false);
        user.setPasswordResetSupportRequired(false);
        userRepository.saveAndFlush(user);
        insertIdentity(provider, issuer, subject, identityTenantId, userId, actorUserId);
    }

    public Provider requireProvider(String issuer) {
        Provider provider = properties.providerOrNull(issuer);
        if (provider == null) {
            throw new BadCredentialsException("External identity provider is not trusted");
        }
        return provider;
    }

    private Provider requireAdminProvisioning(String issuer) {
        Provider provider = requireProvider(issuer);
        if (provider.provisioningMode() != ExternalIdpProperties.ProvisioningMode.ADMIN) {
            throw new ApiException(
                    "This identity provider uses invitation-based provisioning",
                    HttpStatus.CONFLICT);
        }
        return provider;
    }

    private void insertIdentity(
            Provider provider,
            String issuer,
            String subject,
            UUID identityTenantId,
            UUID userId,
            UUID actorUserId) {
        insertIdentity(
                provider,
                issuer,
                subject,
                identityTenantId,
                userId,
                actorUserId,
                tenantScopeService.requireTenantId());
    }

    private void insertIdentity(
            Provider provider,
            String issuer,
            String subject,
            UUID identityTenantId,
            UUID userId,
            UUID actorUserId,
            UUID auditTenantId) {
        try {
            jdbcTemplate.update(
                    """
                    INSERT INTO javara_external_identities
                        (issuer_uri, subject, tenant_id, user_id, linked_by)
                    VALUES (?, ?, ?, ?, ?)
                    """,
                    issuer,
                    subject,
                    identityTenantId,
                    userId,
                    actorUserId);
        } catch (DuplicateKeyException exception) {
            throw new ApiException(
                    "External identity is already linked; relinking requires an explicit administrative process",
                    HttpStatus.CONFLICT);
        }
        roleAuditService.record(
                RoleAuditService.EventType.EXTERNAL_IDENTITY_LINKED,
                auditTenantId,
                actorUserId,
                userId,
                null,
                null,
                Map.of(
                        "provider", provider.id(),
                        "subjectHash", hashSubject(subject)));
    }

    @Transactional
    public void revoke(UUID identityId, UUID actorUserId) {
        UUID tenantId = tenantScopeService.requireTenantId();
        UUID identityTenantId = tenantScopeService.identityTenantId();
        List<IdentityRow> identities = jdbcTemplate.query(
                """
                SELECT id, issuer_uri, subject, user_id, tenant_id
                FROM javara_external_identities
                WHERE id = ?
                  AND tenant_id IS NOT DISTINCT FROM ?
                  AND revoked_at IS NULL
                FOR UPDATE
                """,
                (result, rowNumber) -> new IdentityRow(
                        result.getObject("id", UUID.class),
                        result.getString("issuer_uri"),
                        result.getString("subject"),
                        result.getObject("user_id", UUID.class),
                        result.getObject("tenant_id", UUID.class)),
                identityId,
                identityTenantId);
        if (identities.isEmpty()) {
            throw new ApiException("External identity was not found", HttpStatus.NOT_FOUND);
        }
        IdentityRow identity = identities.getFirst();
        if (identity.tenantId() == null
                && tenantScopeService.isSharedMode()
                && !isPlatformAdministrator(actorUserId)) {
            throw new ApiException(
                    "Revoking a global identity link in SHARED mode requires platform administration",
                    HttpStatus.FORBIDDEN);
        }

        jdbcTemplate.update(
                "UPDATE javara_external_identities SET revoked_at = CURRENT_TIMESTAMP WHERE id = ?",
                identity.id());
        roleAuditService.record(
                RoleAuditService.EventType.EXTERNAL_IDENTITY_REVOKED,
                tenantId,
                actorUserId,
                identity.userId(),
                null,
                Map.of("provider", providerId(identity.issuerUri()),
                        "subjectHash", hashSubject(identity.subject())),
                null);
    }

    @Transactional(readOnly = true)
    public List<ExternalIdentityLinkResponse> listForUser(UUID userId) {
        UUID tenantId = tenantScopeService.requireTenantId();
        if (userRepository.findMemberById(userId, tenantId).isEmpty()) {
            throw new ApiException(
                    "Active tenant user was not found", HttpStatus.NOT_FOUND);
        }
        UUID identityTenantId = tenantScopeService.identityTenantId();
        return jdbcTemplate.query(
                """
                SELECT id, issuer_uri, user_id, tenant_id, linked_at, revoked_at
                FROM javara_external_identities
                WHERE user_id = ?
                  AND tenant_id IS NOT DISTINCT FROM ?
                ORDER BY linked_at DESC, id
                """,
                (result, rowNumber) -> {
                    String issuer = result.getString("issuer_uri");
                    java.sql.Timestamp revokedAt = result.getTimestamp("revoked_at");
                    return new ExternalIdentityLinkResponse(
                            result.getObject("id", UUID.class),
                            providerId(issuer),
                            issuer,
                            result.getObject("user_id", UUID.class),
                            result.getObject("tenant_id", UUID.class),
                            result.getTimestamp("linked_at").toInstant(),
                            revokedAt == null ? null : revokedAt.toInstant());
                },
                userId,
                identityTenantId);
    }

    private void requireRoleAssignmentPermission(
            List<String> roleKeys, UUID actorUserId, UUID tenantId) {
        List<String> requestedRoles = roleKeys == null ? List.of() : roleKeys;
        if (requestedRoles.stream().anyMatch(role -> !"USER".equals(role))
                && !userRepository.hasPermission(actorUserId, "roles:assign", tenantId)) {
            throw new ApiException(
                    "Assigning privileged roles requires roles:assign permission",
                    HttpStatus.FORBIDDEN);
        }
    }

    public boolean hasActiveIdentityLink(UUID userId, UUID identityTenantId) {
        Boolean active = jdbcTemplate.queryForObject(
                """
                SELECT EXISTS (
                    SELECT 1
                    FROM javara_external_identities
                    WHERE user_id = ?
                      AND tenant_id IS NOT DISTINCT FROM ?
                      AND revoked_at IS NULL
                )
                """,
                Boolean.class,
                userId,
                identityTenantId);
        return Boolean.TRUE.equals(active);
    }

    public boolean isPlatformAdministrator(UUID userId) {
        Boolean administrator = jdbcTemplate.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM javara_platform_administrators WHERE user_id = ?)",
                Boolean.class,
                userId);
        return Boolean.TRUE.equals(administrator);
    }

    private String providerId(String issuer) {
        Provider provider = properties.providerOrNull(issuer);
        return provider == null ? "unknown" : provider.id();
    }

    private static void validateIdentity(String issuer, String subject) {
        if (issuer == null || issuer.isBlank() || issuer.length() > 1024
                || subject == null || subject.isBlank() || subject.length() > 512) {
            throw new ApiException(
                    "External issuer and subject are required and must be within supported lengths",
                    HttpStatus.BAD_REQUEST);
        }
    }

    private static String hashSubject(String subject) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(subject.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    private record IdentityRow(
            UUID id,
            String issuerUri,
            String subject,
            UUID userId,
            UUID tenantId) {}
}
