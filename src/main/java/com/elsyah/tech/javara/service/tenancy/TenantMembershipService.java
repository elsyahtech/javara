package com.elsyah.tech.javara.service.tenancy;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.context.annotation.Conditional;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.elsyah.tech.javara.exception.ApiException;
import com.elsyah.tech.javara.middleware.feature.IdentityManagementCondition;
import com.elsyah.tech.javara.middleware.tenancy.TenantScopeService;
import com.elsyah.tech.javara.repository.user.UserRepository;
import com.elsyah.tech.javara.service.user.RoleAuditService;
import com.elsyah.tech.javara.service.user.RoleAuditService.MembershipEventType;

/**
 * Service for managing tenant memberships.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-29
 * @contact: https://www.linkedin.com/in/elmansyah
 */
@Service
@Conditional(IdentityManagementCondition.class)
public class TenantMembershipService {
    private final JdbcTemplate jdbcTemplate;
    private final UserRepository userRepository;
    private final TenantScopeService tenantScopeService;
    private final RoleAuditService roleAuditService;

    public TenantMembershipService(
            JdbcTemplate jdbcTemplate,
            UserRepository userRepository,
            TenantScopeService tenantScopeService,
            RoleAuditService roleAuditService) {
        this.jdbcTemplate = jdbcTemplate;
        this.userRepository = userRepository;
        this.tenantScopeService = tenantScopeService;
        this.roleAuditService = roleAuditService;
    }

    @Transactional
    public String suspend(UUID userId, UUID actorUserId) {
        return updateMembership(
                userId,
                actorUserId,
                "SUSPENDED",
                MembershipEventType.MEMBERSHIP_SUSPENDED);
    }

    @Transactional
    public String reactivate(UUID userId, UUID actorUserId) {
        return updateMembership(
                userId,
                actorUserId,
                "ACTIVE",
                MembershipEventType.MEMBERSHIP_REACTIVATED);
    }

    private String updateMembership(
            UUID userId,
            UUID actorUserId,
            String nextStatus,
            MembershipEventType eventType) {
        UUID tenantId = tenantScopeService.requireTenantId();
        List<UUID> tenantRows = jdbcTemplate.queryForList(
                """
                SELECT id
                FROM javara_tenants
                WHERE id = ? AND status = 'ACTIVE'
                FOR UPDATE
                """,
                UUID.class,
                tenantId);
        if (tenantRows.size() != 1) {
            throw new ApiException("Tenant not found", HttpStatus.NOT_FOUND);
        }

        List<String> statuses = jdbcTemplate.queryForList(
                """
                SELECT membership.status
                FROM javara_tenant_memberships membership
                JOIN javara_users user_record ON user_record.id = membership.user_id
                WHERE membership.user_id = ?
                  AND membership.tenant_id = ?
                  AND user_record.deleted_at IS NULL
                FOR UPDATE OF membership
                """,
                String.class,
                userId,
                tenantId);
        if (statuses.isEmpty()) {
            throw new ApiException("Tenant member not found", HttpStatus.NOT_FOUND);
        }

        String currentStatus = statuses.getFirst();
        if (currentStatus.equals(nextStatus)) {
            return currentStatus;
        }
        if ("SUSPENDED".equals(nextStatus)
                && userRepository.hasPermission(userId, "roles:assign", tenantId)
                && userRepository.countActiveRoleManagers(tenantId) <= 1) {
            throw new ApiException(
                    "The final tenant role manager cannot be suspended", HttpStatus.CONFLICT);
        }

        int updated = jdbcTemplate.update(
                """
                UPDATE javara_tenant_memberships
                SET status = ?,
                    authorization_revision = authorization_revision + 1
                WHERE user_id = ? AND tenant_id = ? AND status = ?
                """,
                nextStatus,
                userId,
                tenantId,
                currentStatus);
        if (updated != 1) {
            throw new IllegalStateException("Tenant membership status was not updated");
        }
        roleAuditService.recordMembership(
                eventType,
                tenantId,
                actorUserId,
                userId,
                Map.of("status", currentStatus),
                Map.of("status", nextStatus));
        return nextStatus;
    }
}
