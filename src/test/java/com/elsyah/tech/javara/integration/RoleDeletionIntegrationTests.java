package com.elsyah.tech.javara.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.annotation.Transactional;

import tools.jackson.databind.ObjectMapper;

import com.elsyah.tech.javara.entity.user.UserEntity;
import com.elsyah.tech.javara.exception.ApiException;
import com.elsyah.tech.javara.middleware.security.RoleDeletionProperties;
import com.elsyah.tech.javara.middleware.security.RoleDeletionProperties.DeletionMode;
import com.elsyah.tech.javara.middleware.tenancy.TenantContextHolder;
import com.elsyah.tech.javara.middleware.tenancy.TenantContextHolder.TenantContext;
import com.elsyah.tech.javara.middleware.tenancy.TenantScopeService;
import com.elsyah.tech.javara.repository.user.UserRepository;
import com.elsyah.tech.javara.service.user.RoleAuditService;
import com.elsyah.tech.javara.service.user.UserRoleService;
import com.elsyah.tech.javara.testsupport.PostgresRedisTestSupport;

@SpringBootTest(properties = {
        "app.security.jwt.signing-key=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "app.security.jwt.transport=BEARER",
        "app.security.bootstrap-admin.enabled=false",
        "app.security.roles.deletion-mode=HARD",
        "spring.datasource.hikari.maximum-pool-size=4"
})
class RoleDeletionIntegrationTests extends PostgresRedisTestSupport {
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private UserRoleService userRoleService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private RoleAuditService roleAuditService;

    @Autowired
    private TenantScopeService tenantScopeService;

    @Test
    @Transactional
    void hardModePhysicallyDeletesAnUnassignedRole() {
        String roleKey = "HARD_DELETE_" + UUID.randomUUID().toString()
                .replace("-", "")
                .toUpperCase(Locale.ROOT);
        UUID roleId = UUID.randomUUID();
        jdbcTemplate.update(
                """
                INSERT INTO javara_user_roles (id, role_key, display_name)
                VALUES (?, ?, 'Hard deletion test')
                """,
                roleId,
                roleKey);
        assertEquals(
                1,
                jdbcTemplate.update(
                        """
                        INSERT INTO javara_user_role_details (role_id, permission_key)
                        VALUES (?, 'auth:self')
                        """,
                        roleId));

        userRoleService.deleteRole(roleKey, null);

        assertEquals(
                0,
                jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM javara_user_roles WHERE role_key = ?",
                        Integer.class,
                        roleKey));
        assertEquals(
                1,
                jdbcTemplate.queryForObject(
                        """
                        SELECT COUNT(*) FROM javara_platform_role_audit_events
                        WHERE role_key = ? AND event_type = 'ROLE_DELETED'
                        """,
                        Integer.class,
                        roleKey));
    }

    @Test
    void roleAssignmentAndDeletionSerializeOnTheRoleRow() throws Exception {
        runRoleAssignmentAndDeletionRace(userRoleService, false);
    }

    @Test
    void softRoleAssignmentAndDeletionSerializeOnTheRoleRow() throws Exception {
        UserRoleService softRoleService = new UserRoleService(
                jdbcTemplate,
                redisTemplate,
                objectMapper,
                roleAuditService,
                tenantScopeService,
                new RoleDeletionProperties(DeletionMode.SOFT));
        runRoleAssignmentAndDeletionRace(softRoleService, true);
    }

    private void runRoleAssignmentAndDeletionRace(
            UserRoleService roleService, boolean softDeletion) throws Exception {
        UUID userId = UUID.randomUUID();
        String roleKey = "RACE_ASSIGN_" + UUID.randomUUID().toString()
                .replace("-", "")
                .toUpperCase(Locale.ROOT);
        String reverseRoleKey = "RACE_DELETE_" + UUID.randomUUID().toString()
                .replace("-", "")
                .toUpperCase(Locale.ROOT);
        UUID tenantId = jdbcTemplate.queryForObject(
                """
                SELECT id
                FROM javara_tenants
                WHERE tenant_key = 'default' AND status = 'ACTIVE'
                """,
                UUID.class);
        TenantContext tenantContext = new TenantContext(tenantId, "default");
        UserEntity user = new UserEntity();
        user.setId(userId);
        user.setEmail("role-race-" + userId + "@example.test");
        user.setPassword("not-used-by-this-test");
        userRepository.saveAndFlush(user);
        userRoleService.assignInitialRoles(userId, tenantId, List.of("USER"));
        createUnassignedRole(roleKey);
        createUnassignedRole(reverseRoleKey);

        try {
            assertAssignmentWinsAgainstDelete(
                    roleService, userId, tenantContext, roleKey);
            assertDeleteWinsAgainstAssignment(
                    roleService, userId, tenantContext, reverseRoleKey, softDeletion);
        } finally {
            jdbcTemplate.update(
                    "DELETE FROM javara_user_role_assignments WHERE user_id = ?",
                    userId);
            jdbcTemplate.update(
                    "DELETE FROM javara_tenant_memberships WHERE user_id = ?",
                    userId);
            jdbcTemplate.update(
                    "DELETE FROM javara_user_roles WHERE role_key IN (?, ?)",
                    roleKey,
                    reverseRoleKey);
            userRepository.deleteById(userId);
        }
    }

    private void assertAssignmentWinsAgainstDelete(
            UserRoleService roleService,
            UUID userId,
            TenantContext tenantContext,
            String roleKey) throws Exception {
        TransactionTemplate transactions = new TransactionTemplate(transactionManager);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch assignmentHoldsRole = new CountDownLatch(1);
        CountDownLatch releaseAssignment = new CountDownLatch(1);
        CountDownLatch deleteStarted = new CountDownLatch(1);
        AtomicInteger assignmentBackend = new AtomicInteger();
        AtomicInteger deleteBackend = new AtomicInteger();
        try {
            Future<?> assignment = executor.submit(() -> transactions.execute(status -> {
                TenantContextHolder.set(tenantContext);
                try {
                    assignmentBackend.set(currentBackendPid());
                    roleService.replaceUserRoles(userId, null, List.of("USER", roleKey));
                    assignmentHoldsRole.countDown();
                    await(releaseAssignment);
                    return null;
                } finally {
                    TenantContextHolder.clear();
                }
            }));
            assertTrue(assignmentHoldsRole.await(5, TimeUnit.SECONDS));

            Future<ApiException> deletion = executor.submit(() -> {
                deleteStarted.countDown();
                return captureApiException(() -> transactions.execute(status -> {
                    deleteBackend.set(currentBackendPid());
                    roleService.deleteRole(roleKey, null);
                    return null;
                }));
            });
            assertTrue(deleteStarted.await(5, TimeUnit.SECONDS));
            awaitBlockedBy(assignmentBackend.get(), deleteBackend);
            releaseAssignment.countDown();

            assignment.get(5, TimeUnit.SECONDS);
            ApiException failure = deletion.get(5, TimeUnit.SECONDS);
            assertNotNull(failure);
            assertEquals(org.springframework.http.HttpStatus.CONFLICT, failure.getHttpStatus());
            assertEquals(1, countForRole(
                    "SELECT COUNT(*) FROM javara_user_role_assignments assignment "
                            + "JOIN javara_user_roles role ON role.id = assignment.role_id "
                            + "WHERE role.role_key = ? AND role.active = TRUE",
                    roleKey));
        } finally {
            releaseAssignment.countDown();
            executor.shutdownNow();
            executor.awaitTermination(5, TimeUnit.SECONDS);
        }
    }

    private void assertDeleteWinsAgainstAssignment(
            UserRoleService roleService,
            UUID userId,
            TenantContext tenantContext,
            String roleKey,
            boolean softDeletion) throws Exception {
        TransactionTemplate transactions = new TransactionTemplate(transactionManager);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch deletionHoldsRole = new CountDownLatch(1);
        CountDownLatch releaseDeletion = new CountDownLatch(1);
        CountDownLatch assignmentStarted = new CountDownLatch(1);
        AtomicInteger deletionBackend = new AtomicInteger();
        AtomicInteger assignmentBackend = new AtomicInteger();
        try {
            Future<?> deletion = executor.submit(() -> transactions.execute(status -> {
                deletionBackend.set(currentBackendPid());
                roleService.deleteRole(roleKey, null);
                deletionHoldsRole.countDown();
                await(releaseDeletion);
                return null;
            }));
            assertTrue(deletionHoldsRole.await(5, TimeUnit.SECONDS));

            Future<ApiException> assignment = executor.submit(() -> {
                assignmentStarted.countDown();
                return captureApiException(() -> transactions.execute(status -> {
                    TenantContextHolder.set(tenantContext);
                    try {
                        assignmentBackend.set(currentBackendPid());
                        roleService.replaceUserRoles(
                                userId, null, List.of("USER", roleKey));
                        return null;
                    } finally {
                        TenantContextHolder.clear();
                    }
                }));
            });
            assertTrue(assignmentStarted.await(5, TimeUnit.SECONDS));
            awaitBlockedBy(deletionBackend.get(), assignmentBackend);
            releaseDeletion.countDown();

            deletion.get(5, TimeUnit.SECONDS);
            ApiException failure = assignment.get(5, TimeUnit.SECONDS);
            assertNotNull(failure);
            assertEquals(org.springframework.http.HttpStatus.CONFLICT, failure.getHttpStatus());
            if (softDeletion) {
                assertEquals(
                        1,
                        countForRole(
                                """
                                SELECT COUNT(*) FROM javara_user_roles
                                WHERE role_key = ? AND active = FALSE
                                  AND deleted_at IS NOT NULL AND deleted_by IS NULL
                                """,
                                roleKey));
            } else {
                assertEquals(
                        0,
                        countForRole(
                                "SELECT COUNT(*) FROM javara_user_roles WHERE role_key = ?",
                                roleKey));
            }
            List<String> assignedRoles = jdbcTemplate.queryForList(
                    """
                    SELECT role.role_key
                    FROM javara_user_role_assignments assignment
                    JOIN javara_user_roles role ON role.id = assignment.role_id
                    WHERE assignment.user_id = ?
                    ORDER BY role.role_key
                    """,
                    String.class,
                    userId);
            assertTrue(assignedRoles.contains("USER"));
            assertFalse(assignedRoles.contains(roleKey));
        } finally {
            releaseDeletion.countDown();
            executor.shutdownNow();
            executor.awaitTermination(5, TimeUnit.SECONDS);
        }
    }

    private void createUnassignedRole(String roleKey) {
        UUID roleId = UUID.randomUUID();
        jdbcTemplate.update(
                """
                INSERT INTO javara_user_roles (id, role_key, display_name)
                VALUES (?, ?, 'Concurrency test role')
                """,
                roleId,
                roleKey);
        jdbcTemplate.update(
                """
                INSERT INTO javara_user_role_details (role_id, permission_key)
                VALUES (?, 'auth:self')
                """,
                roleId);
    }

    private int currentBackendPid() {
        return jdbcTemplate.queryForObject("SELECT pg_backend_pid()", Integer.class);
    }

    private int countForRole(String query, String roleKey) {
        return jdbcTemplate.queryForObject(query, Integer.class, roleKey);
    }

    private void awaitBlockedBy(int blockingBackend, AtomicInteger waitingBackend)
            throws InterruptedException {
        long deadline = System.nanoTime() + Duration.ofSeconds(5).toNanos();
        while (System.nanoTime() < deadline) {
            int waitingPid = waitingBackend.get();
            if (waitingPid != 0
                    && Boolean.TRUE.equals(jdbcTemplate.queryForObject(
                            "SELECT ? = ANY(pg_blocking_pids(?))",
                            Boolean.class,
                            blockingBackend,
                            waitingPid))) {
                return;
            }
            Thread.sleep(10);
        }
        Object waitState = jdbcTemplate.queryForList(
                """
                SELECT pid, state, wait_event_type, wait_event, query,
                       pg_blocking_pids(pid) AS blockers
                FROM pg_stat_activity
                WHERE pid IN (?, ?)
                ORDER BY pid
                """,
                blockingBackend,
                waitingBackend.get());
        throw new AssertionError(
                "Expected the competing transaction to wait on a database lock; "
                        + waitState);
    }

    private ApiException captureApiException(Runnable operation) {
        try {
            operation.run();
            return null;
        } catch (ApiException exception) {
            return exception;
        }
    }

    private void await(CountDownLatch latch) {
        try {
            if (!latch.await(30, TimeUnit.SECONDS)) {
                throw new AssertionError("Timed out waiting to release the held role lock");
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while holding a test role lock", exception);
        }
    }
}
