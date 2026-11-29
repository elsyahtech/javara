package com.elsyah.tech.javara.unit.tenancy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;

import com.elsyah.tech.javara.exception.ApiException;
import com.elsyah.tech.javara.middleware.tenancy.TenantScopeService;
import com.elsyah.tech.javara.repository.user.UserRepository;
import com.elsyah.tech.javara.service.tenancy.TenantMembershipService;
import com.elsyah.tech.javara.service.user.RoleAuditService;
import com.elsyah.tech.javara.service.user.RoleAuditService.MembershipEventType;

class TenantMembershipServiceTests {
    private static final UUID TENANT_ID = UUID.randomUUID();
    private static final UUID MEMBER_ID = UUID.randomUUID();
    private static final UUID ACTOR_ID = UUID.randomUUID();

    @Test
    void suspendsOnlyTheSelectedTenantMembershipAndAuditsTheStateChange() {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        UserRepository userRepository = mock(UserRepository.class);
        TenantScopeService tenantScopeService = mock(TenantScopeService.class);
        RoleAuditService roleAuditService = mock(RoleAuditService.class);
        when(tenantScopeService.requireTenantId()).thenReturn(TENANT_ID);
        when(jdbcTemplate.queryForList(
                        contains("FROM javara_tenants"), eq(UUID.class), eq(TENANT_ID)))
                .thenReturn(List.of(TENANT_ID));
        when(jdbcTemplate.queryForList(
                        contains("FROM javara_tenant_memberships"),
                        eq(String.class),
                        eq(MEMBER_ID),
                        eq(TENANT_ID)))
                .thenReturn(List.of("ACTIVE"));
        when(jdbcTemplate.update(contains("UPDATE javara_tenant_memberships"), any(Object[].class)))
                .thenReturn(1);

        TenantMembershipService service = new TenantMembershipService(
                jdbcTemplate, userRepository, tenantScopeService, roleAuditService);

        assertEquals("SUSPENDED", service.suspend(MEMBER_ID, ACTOR_ID));
        verify(roleAuditService).recordMembership(
                MembershipEventType.MEMBERSHIP_SUSPENDED,
                TENANT_ID,
                ACTOR_ID,
                MEMBER_ID,
                java.util.Map.of("status", "ACTIVE"),
                java.util.Map.of("status", "SUSPENDED"));
    }

    @Test
    void preventsSuspendingTheFinalTenantRoleManager() {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        UserRepository userRepository = mock(UserRepository.class);
        TenantScopeService tenantScopeService = mock(TenantScopeService.class);
        RoleAuditService roleAuditService = mock(RoleAuditService.class);
        when(tenantScopeService.requireTenantId()).thenReturn(TENANT_ID);
        when(jdbcTemplate.queryForList(
                        contains("FROM javara_tenants"), eq(UUID.class), eq(TENANT_ID)))
                .thenReturn(List.of(TENANT_ID));
        when(jdbcTemplate.queryForList(
                        contains("FROM javara_tenant_memberships"),
                        eq(String.class),
                        eq(MEMBER_ID),
                        eq(TENANT_ID)))
                .thenReturn(List.of("ACTIVE"));
        when(userRepository.hasPermission(MEMBER_ID, "roles:assign", TENANT_ID))
                .thenReturn(true);
        when(userRepository.countActiveRoleManagers(TENANT_ID)).thenReturn(1L);

        TenantMembershipService service = new TenantMembershipService(
                jdbcTemplate, userRepository, tenantScopeService, roleAuditService);

        ApiException exception = assertThrows(
                ApiException.class, () -> service.suspend(MEMBER_ID, ACTOR_ID));

        assertEquals(HttpStatus.CONFLICT, exception.getHttpStatus());
        verify(jdbcTemplate, never())
                .update(contains("UPDATE javara_tenant_memberships"), any(Object[].class));
        verify(roleAuditService, never()).recordMembership(
                any(), any(), any(), any(), any(), any());
    }
}
