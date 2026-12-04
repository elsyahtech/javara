package com.elsyah.tech.javara.unit.user.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.ResultSet;
import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import com.elsyah.tech.javara.middleware.security.RoleDeletionProperties;
import com.elsyah.tech.javara.service.user.UserRoleService;
import com.elsyah.tech.javara.service.user.RoleAuditService;
import com.elsyah.tech.javara.middleware.tenancy.TenantScopeService;

import tools.jackson.databind.ObjectMapper;

class UserRoleServiceTests {
    private final UUID userId = UUID.randomUUID();
    private final UUID tenantId = UUID.randomUUID();
    private final JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
    private final StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
    private final ValueOperations<String, String> valueOperations = mock(ValueOperations.class);
    private final RoleAuditService roleAuditService = mock(RoleAuditService.class);
    private final TenantScopeService tenantScopeService = mock(TenantScopeService.class);
    private final UserRoleService userRoleService = new UserRoleService(
            jdbcTemplate,
            redisTemplate,
            new ObjectMapper(),
            roleAuditService,
            tenantScopeService,
            new RoleDeletionProperties(null));

    @BeforeEach
    void setUp() throws Exception {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(tenantScopeService.requireTenantId()).thenReturn(tenantId);
        when(tenantScopeService.currentTenantId()).thenReturn(Optional.of(tenantId));
        doAnswer(invocation -> mapAuthorizationState(invocation.getArgument(1)))
                .when(jdbcTemplate)
                .queryForObject(anyString(), any(RowMapper.class), any(Object[].class));
    }

    @Test
    void cacheHitUsesSnapshotWithoutLoadingRoleAndPermissionRows() {
        when(valueOperations.get(anyString()))
                .thenReturn("""
                        {"roles":["USER"],"authorities":["ROLE_USER","auth:self"]}
                        """);

        Collection<SimpleGrantedAuthority> authorities =
                userRoleService.authoritiesForUser(userId);

        assertEquals(
                List.of("ROLE_USER", "auth:self"),
                authorities.stream().map(SimpleGrantedAuthority::getAuthority).sorted().toList());
        verify(jdbcTemplate, never())
                .query(anyString(), any(RowMapper.class), any(Object[].class));
    }

    @Test
    void platformAdministratorReceivesGlobalRoleCatalogAuthority() {
        when(valueOperations.get(anyString()))
                .thenReturn("""
                        {"roles":["ADMIN"],"authorities":["ROLE_ADMIN","roles:assign"]}
                        """);
        when(jdbcTemplate.queryForObject(
                        contains("javara_platform_administrators"),
                        eq(Boolean.class),
                        eq(userId)))
                .thenReturn(true);

        Collection<SimpleGrantedAuthority> authorities =
                userRoleService.authoritiesForUser(userId);

        assertEquals(
                List.of("ROLE_ADMIN", "platform:roles:manage", "roles:assign"),
                authorities.stream().map(SimpleGrantedAuthority::getAuthority).sorted().toList());
    }

    @Test
    void sharedModeDoesNotGrantGlobalSessionManagementFromTenantRoles() throws Exception {
        when(tenantScopeService.isSharedMode()).thenReturn(true);
        doAnswer(invocation -> {
            RowMapper<?> mapper = invocation.getArgument(1);
            ResultSet resultSet = mock(ResultSet.class);
            when(resultSet.getString("role_key")).thenReturn("ADMIN");
            when(resultSet.getString("permission_key")).thenReturn("sessions:manage");
            return List.of(mapper.mapRow(resultSet, 0));
        }).when(jdbcTemplate).query(anyString(), any(RowMapper.class), any(Object[].class));

        Collection<SimpleGrantedAuthority> authorities =
                userRoleService.authoritiesForUser(userId);

        assertEquals(
                List.of("ROLE_ADMIN"),
                authorities.stream().map(SimpleGrantedAuthority::getAuthority).toList());
    }

    @Test
    void sharedModeFiltersSensitivePermissionsFromPreviouslyCachedAuthoritySnapshots() {
        when(tenantScopeService.isSharedMode()).thenReturn(true);
        when(valueOperations.get(anyString()))
                .thenReturn("""
                        {"roles":["ADMIN"],"authorities":["ROLE_ADMIN","sessions:manage"]}
                        """);

        Collection<SimpleGrantedAuthority> authorities =
                userRoleService.authoritiesForUser(userId);

        assertEquals(
                List.of("ROLE_ADMIN"),
                authorities.stream().map(SimpleGrantedAuthority::getAuthority).toList());
    }

    @Test
    void redisReadAndWriteFailuresFallBackToPostgres() throws Exception {
        doThrow(new RedisConnectionFailureException("Redis unavailable"))
                .when(valueOperations)
                .get(anyString());
        doThrow(new RedisConnectionFailureException("Redis unavailable"))
                .when(valueOperations)
                .set(anyString(), anyString(), any(Duration.class));
        doAnswer(invocation -> List.of(mapRolePermission(invocation.getArgument(1))))
                .when(jdbcTemplate)
                .query(anyString(), any(RowMapper.class), any(Object[].class));

        Collection<SimpleGrantedAuthority> authorities =
                userRoleService.authoritiesForUser(userId);

        assertEquals(
                List.of("ROLE_USER", "auth:self"),
                authorities.stream().map(SimpleGrantedAuthority::getAuthority).sorted().toList());
        verify(jdbcTemplate)
                .query(anyString(), any(RowMapper.class), any(Object[].class));
    }

    @Test
    void databaseRevisionFailureFailsClosed() {
        when(jdbcTemplate.queryForObject(
                        anyString(),
                        any(RowMapper.class),
                        any(Object[].class)))
                .thenThrow(new DataAccessResourceFailureException("PostgreSQL unavailable"));

        assertThrows(
                DataAccessResourceFailureException.class,
                () -> userRoleService.authoritiesForUser(userId));
        verify(valueOperations, never()).get(anyString());
        verify(jdbcTemplate, never())
                .query(anyString(), any(RowMapper.class), any(Object[].class));
    }

    private Object mapAuthorizationState(RowMapper<?> rowMapper) throws Exception {
        ResultSet resultSet = mock(ResultSet.class);
        when(resultSet.getObject("id", UUID.class)).thenReturn(tenantId);
        when(resultSet.getLong("authorization_revision")).thenReturn(1L);
        when(resultSet.getLong("membership_revision")).thenReturn(1L);
        return rowMapper.mapRow(resultSet, 0);
    }

    private Object mapRolePermission(RowMapper<?> rowMapper) throws Exception {
        ResultSet resultSet = mock(ResultSet.class);
        when(resultSet.getString("role_key")).thenReturn("USER");
        when(resultSet.getString("permission_key")).thenReturn("auth:self");
        return rowMapper.mapRow(resultSet, 0);
    }
}
