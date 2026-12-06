package com.elsyah.tech.javara.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.transaction.annotation.Transactional;

import com.elsyah.tech.javara.entity.auth.UserSessionEntity;
import com.elsyah.tech.javara.entity.user.UserEntity;
import com.elsyah.tech.javara.entity.user.UserRole;
import com.elsyah.tech.javara.repository.auth.RefreshTokenRepository;
import com.elsyah.tech.javara.repository.auth.UserSessionRepository;
import com.elsyah.tech.javara.repository.user.UserRepository;
import com.elsyah.tech.javara.service.auth.AccessTokenService;
import com.elsyah.tech.javara.service.auth.AuthService;
import com.elsyah.tech.javara.service.auth.AuthServiceResult;
import com.elsyah.tech.javara.service.user.BootstrapAdminService;
import com.elsyah.tech.javara.request.auth.LoginRequest;
import com.elsyah.tech.javara.request.user.RoleRequest;
import com.elsyah.tech.javara.request.user.UserRequest;
import com.elsyah.tech.javara.request.user.UserUpdateRequest;
import com.elsyah.tech.javara.testsupport.PostgresRedisTestSupport;
import com.elsyah.tech.javara.testsupport.SessionTokenTestSupport;
import com.elsyah.tech.javara.service.user.UserService;
import com.elsyah.tech.javara.service.user.UserRoleService;
import com.elsyah.tech.javara.utils.security.PasswordHashService;

@SpringBootTest(properties = {
        "app.security.jwt.signing-key=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "app.security.jwt.transport=BEARER",
        "app.security.bootstrap-admin.enabled=false"
})
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
class SecurityAuthorizationIntegrationTests extends PostgresRedisTestSupport {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AccessTokenService accessTokenService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private UserSessionRepository userSessionRepository;

    @Autowired
    private PasswordHashService passwordHashService;

    @Autowired
    private AuthService authService;

    @Autowired
    private BootstrapAdminService bootstrapAdminService;

    @Autowired
    private UserService userService;

    @Autowired
    private UserRoleService userRoleService;

    @Autowired
    private JwtDecoder jwtDecoder;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private final List<UUID> createdUserIds = new ArrayList<>();
    private final List<UUID> createdPlatformAdminIds = new ArrayList<>();
    private final List<String> createdRoleKeys = new ArrayList<>();

    @Test
    @Transactional
    void idleTimeoutCanBeDisabledForSessionQueriesAndTouches() {
        UserEntity user = createUser("idle-policy-password");
        Instant now = Instant.now();
        Instant lastActivity = now.minus(Duration.ofHours(2));
        UserSessionEntity session = new UserSessionEntity();
        session.setId(UUID.randomUUID());
        session.setUserId(user.getId());
        session.setStartedAt(lastActivity);
        session.setLastActivityAt(lastActivity);
        session.setExpiresAt(now.plus(Duration.ofHours(6)));
        session.setAuthenticationMethods("pwd");
        session.setCreatedAt(lastActivity);
        userSessionRepository.saveAndFlush(session);

        Instant idleDeadline = now.minus(Duration.ofMinutes(15));
        assertEquals(
                0L,
                userSessionRepository.countActiveSessions(
                        user.getId(), now, true, idleDeadline));
        assertEquals(
                1L,
                userSessionRepository.countActiveSessions(
                        user.getId(), now, false, idleDeadline));
        assertEquals(
                0,
                userSessionRepository.findActiveSessions(
                        user.getId(), now, true, idleDeadline).size());
        assertEquals(
                1,
                userSessionRepository.findActiveSessions(
                        user.getId(), now, false, idleDeadline).size());
        assertEquals(
                0,
                userSessionRepository.touchActiveSession(
                        session.getId(), user.getId(), now, true, idleDeadline));
        assertEquals(
                1,
                userSessionRepository.touchActiveSession(
                        session.getId(), user.getId(), now, false, idleDeadline));
    }

    @AfterEach
    void cleanUpTestUser() {
        for (UUID userId : createdPlatformAdminIds) {
            jdbcTemplate.update(
                    "DELETE FROM javara_platform_administrators WHERE user_id = ?",
                    userId);
        }
        createdPlatformAdminIds.clear();
        for (UUID userId : createdUserIds) {
            clearAuthorizationCache(userId);
            refreshTokenRepository.deleteByUserId(userId);
            userRepository.deleteById(userId);
        }
        createdUserIds.clear();
        for (String roleKey : createdRoleKeys) {
            jdbcTemplate.update(
                    "DELETE FROM javara_user_roles WHERE role_key = ?",
                    roleKey);
        }
        createdRoleKeys.clear();
    }

    @Test
    void wrongBootstrapPasswordIsDeniedWithoutCreatingSession() throws Exception {
        String email = "bootstrap-" + UUID.randomUUID() + "@example.com";
        String password = "Bootstrap-Integration-Password-27!";
        bootstrapAdminService.createInitialAdmin(email, password);
        UserEntity admin = userRepository.findGlobalByEmail(email).orElseThrow();
        createdUserIds.add(admin.getId());
        createdPlatformAdminIds.add(admin.getId());

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "%s",
                                  "password": "Wrong-Bootstrap-Password-29!"
                                }
                                """.formatted(email)))
                .andExpect(status().isUnauthorized());

        assertTrue(refreshTokenRepository
                .findByUserIdAndRevokedAtIsNull(admin.getId()).isEmpty());
        assertEquals(
                0L,
                userSessionRepository.findAll().stream()
                        .filter(session -> session.getUserId().equals(admin.getId()))
                        .count());
    }

    // Verifies that the welcome endpoint is public while user endpoints reject anonymous requests.
    @Test
    void welcomeIsPublicAndUsersRequireAuthentication() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/users"))
                .andExpect(status().isUnauthorized());
    }

    // Verifies that an authenticated USER cannot list all accounts.
    @Test
    void ordinaryUserCannotListAllUsers() throws Exception {
        String token = tokenFor(UUID.randomUUID());

        mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    // Verifies that an ADMIN token carries the authority required to list user accounts.
    @Test
    void adminCanListAllUsers() throws Exception {
        UserEntity admin = new UserEntity();
        admin.setId(UUID.randomUUID());
        admin.setEmail("admin-" + UUID.randomUUID() + "@example.com");
        String adminToken = tokenFor(admin, UserRole.ADMIN);

        UserEntity existingUser = new UserEntity();
        existingUser.setId(UUID.randomUUID());
        existingUser.setEmail("authorization-" + existingUser.getId() + "@example.com");
        existingUser.setPassword(passwordHashService.encode("unused-test-password"));
        existingUser.setIsActive(true);
        userRepository.saveAndFlush(existingUser);
        createdUserIds.add(existingUser.getId());

        mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
    }

    @Test
    void databaseRoleChangesImmediatelyUpdateExistingJwtAuthorization() throws Exception {
        UserEntity admin = createUser("role-manager-password", UserRole.ADMIN);
        grantPlatformAdministration(admin);
        String adminToken = tokenFor(admin);
        UserEntity reader = createUser("reader-password");
        String readerToken = tokenFor(reader);
        String readerRoleKey = "REPORT_" + UUID.randomUUID().toString()
                .replace("-", "").substring(0, 12).toUpperCase();

        mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", "Bearer " + readerToken))
                .andExpect(status().isForbidden());
        Set<String> initialCacheKeys = authorizationCacheKeys(reader.getId());
        assertEquals(1, initialCacheKeys.size());

        String roleRequest = """
                {
                  "key": "%s",
                  "displayName": "Report reader",
                  "description": "Read-only user listing",
                  "permissions": ["users:read"]
                }
                """.formatted(readerRoleKey);
        mockMvc.perform(post("/api/v1/roles")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(roleRequest))
                .andExpect(status().isCreated());
        createdRoleKeys.add(readerRoleKey);

        mockMvc.perform(put("/api/v1/users/{userId}/roles", reader.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roles\":[\"" + readerRoleKey + "\"]}"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", "Bearer " + readerToken))
                .andExpect(status().isOk());
        Set<String> assignedRoleCacheKeys = authorizationCacheKeys(reader.getId());
        assertTrue(assignedRoleCacheKeys.size() > initialCacheKeys.size());

        String revokedPermissionRequest = """
                {
                  "key": "%s",
                  "displayName": "Report reader",
                  "description": "Read-only user listing",
                  "permissions": ["sessions:manage"]
                }
                """.formatted(readerRoleKey);
        mockMvc.perform(put("/api/v1/roles/{roleKey}", readerRoleKey)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(revokedPermissionRequest))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", "Bearer " + readerToken))
                .andExpect(status().isForbidden());

        userRoleService.replaceUserRoles(reader.getId(), admin.getId(), List.of("USER"));
        mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", "Bearer " + readerToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void roleManagementEndpointsRequirePermissionAndPreserveBaselineUserRole() throws Exception {
        UserEntity admin = createUser("role-api-admin-password", UserRole.ADMIN);
        grantPlatformAdministration(admin);
        String adminToken = tokenFor(admin);
        UserEntity ordinaryUser = createUser("role-api-user-password");
        String userToken = tokenFor(ordinaryUser);
        String readerRoleKey = "API_READER_" + UUID.randomUUID().toString()
                .replace("-", "").substring(0, 10).toUpperCase();

        mockMvc.perform(get("/api/v1/roles")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/roles")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/users/{userId}/roles", ordinaryUser.getId())
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0]").value("USER"));
        mockMvc.perform(get("/api/v1/users/{userId}/roles", admin.getId())
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/v1/users/{userId}/roles", ordinaryUser.getId())
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roles\":[\"USER\"]}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/roles")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "key": "%s",
                                  "displayName": "API reader",
                                  "description": "Read user accounts",
                                  "permissions": ["users:read"]
                                }
                                """.formatted(readerRoleKey)))
                .andExpect(status().isCreated());
        createdRoleKeys.add(readerRoleKey);

        mockMvc.perform(put("/api/v1/users/{userId}/roles", ordinaryUser.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roles\":[\"" + readerRoleKey + "\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value(org.hamcrest.Matchers.containsInAnyOrder(
                        "USER", readerRoleKey)));
        assertTrue(userRoleService.rolesForUser(ordinaryUser.getId()).contains("USER"));
        mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/v1/users/{userId}/roles", admin.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roles\":[\"USER\"]}"))
                .andExpect(status().isConflict());

        mockMvc.perform(put("/api/v1/roles/USER")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "key": "USER",
                                  "displayName": "Changed user",
                                  "description": "Should be rejected",
                                  "permissions": ["auth:self"]
                                }
                                """))
                .andExpect(status().isConflict());
    }

    @Test
    void inactiveUserRoleResponsesShowAssignmentsWithoutGrantingEffectiveAuthorities() throws Exception {
        UserEntity admin = createUser("inactive-role-admin-password", UserRole.ADMIN);
        grantPlatformAdministration(admin);
        String adminToken = tokenFor(admin);
        UserEntity actor = createUser("inactive-role-actor-password");
        String actorToken = tokenFor(actor);
        UserEntity target = createUser("inactive-role-target-password");

        assertEquals(
                HttpStatus.OK,
                userService.updateUser(
                        target.getId(),
                        new UserUpdateRequest(null, false))
                        .status());
        assertTrue(userRoleService.rolesForUser(target.getId()).isEmpty());

        mockMvc.perform(get("/api/v1/users/{userId}/roles", target.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0]").value("USER"));

        mockMvc.perform(put("/api/v1/users/{userId}/roles", target.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roles\":[\"USER\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0]").value("USER"));

        mockMvc.perform(get("/api/v1/users/{userId}", target.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.roles[0]").value("USER"))
                .andExpect(jsonPath("$.data.isActive").value(false));

        mockMvc.perform(put("/api/v1/users/{userId}/roles", target.getId())
                        .header("Authorization", "Bearer " + actorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roles\":[\"USER\"]}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/admin/role-audit?page=0&size=100")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].eventType")
                        .value("USER_ROLE_ASSIGNMENT_REPLACED"))
                .andExpect(jsonPath("$.data[0].targetUserId").value(target.getId().toString()))
                .andExpect(jsonPath("$.data[0].afterState[0]").value("USER"));

        assertTrue(userRoleService.rolesForUser(target.getId()).isEmpty());
    }

    @Test
    void inactiveUserCanReceiveElevatedRolesButMustReauthenticateAfterReactivation()
            throws Exception {
        String targetPassword = "inactive-elevation-target-password";
        UserEntity admin = createUser("inactive-elevation-admin-password", UserRole.ADMIN);
        grantPlatformAdministration(admin);
        String adminToken = tokenFor(admin);
        UserEntity target = createUser(targetPassword);
        AuthServiceResult initialLogin =
                authService.login(new LoginRequest(target.getEmail(), targetPassword));
        assertEquals(HttpStatus.OK, initialLogin.status());
        String targetUserPath = "/api/v1/users/" + target.getId();
        String targetRolesPath = targetUserPath + "/roles";

        String customRoleKey = "INACTIVE_READER_" + UUID.randomUUID().toString()
                .replace("-", "").substring(0, 12).toUpperCase();
        String customRoleRequest = """
                {
                  "key": "%s",
                  "displayName": "Inactive account reader",
                  "description": "Reader role for inactive-account regression",
                  "permissions": ["users:read"]
                }
                """.formatted(customRoleKey);
        mockMvc.perform(post("/api/v1/roles")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(customRoleRequest))
                .andExpect(status().isCreated());
        createdRoleKeys.add(customRoleKey);

        mockMvc.perform(put(targetUserPath)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isActive\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isActive").value(false));
        assertTrue(userRoleService.rolesForUser(target.getId()).isEmpty());
        assertTrue(userRoleService.authoritiesForUser(target.getId()).isEmpty());

        mockMvc.perform(put(targetRolesPath)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roles\":[\"" + customRoleKey + "\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value(
                        org.hamcrest.Matchers.containsInAnyOrder("USER", customRoleKey)));
        assertTrue(userRoleService.rolesForUser(target.getId()).isEmpty());
        assertTrue(userRoleService.authoritiesForUser(target.getId()).isEmpty());

        mockMvc.perform(get(targetUserPath)
                        .header("Authorization", "Bearer " + initialLogin.accessToken()))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + initialLogin.refreshToken() + "\"}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(put(targetUserPath)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isActive\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isActive").value(true));
        assertTrue(userRoleService.rolesForUser(target.getId()).contains(customRoleKey));
        assertTrue(userRoleService.authoritiesForUser(target.getId()).stream()
                .anyMatch(authority -> authority.getAuthority().equals("users:read")));
        mockMvc.perform(get(targetUserPath)
                        .header("Authorization", "Bearer " + initialLogin.accessToken()))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + initialLogin.refreshToken() + "\"}"))
                .andExpect(status().isUnauthorized());

        AuthServiceResult customRoleLogin =
                authService.login(new LoginRequest(target.getEmail(), targetPassword));
        assertEquals(HttpStatus.OK, customRoleLogin.status());
        mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", "Bearer " + customRoleLogin.accessToken()))
                .andExpect(status().isOk());

        mockMvc.perform(put(targetUserPath)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isActive\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isActive").value(false));
        assertTrue(userRoleService.rolesForUser(target.getId()).isEmpty());
        assertTrue(userRoleService.authoritiesForUser(target.getId()).isEmpty());

        mockMvc.perform(put(targetRolesPath)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roles\":[\"ADMIN\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value(
                        org.hamcrest.Matchers.containsInAnyOrder("USER", "ADMIN")));
        assertTrue(userRoleService.rolesForUser(target.getId()).isEmpty());
        assertTrue(userRoleService.authoritiesForUser(target.getId()).isEmpty());

        mockMvc.perform(put(targetUserPath)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isActive\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isActive").value(true));
        assertTrue(userRoleService.rolesForUser(target.getId()).contains("ADMIN"));
        assertTrue(userRoleService.authoritiesForUser(target.getId()).stream()
                .anyMatch(authority -> authority.getAuthority().equals("users:manage")));

        mockMvc.perform(get(targetUserPath)
                        .header("Authorization", "Bearer " + customRoleLogin.accessToken()))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + customRoleLogin.refreshToken() + "\"}"))
                .andExpect(status().isUnauthorized());

        AuthServiceResult adminRoleLogin =
                authService.login(new LoginRequest(target.getEmail(), targetPassword));
        assertEquals(HttpStatus.OK, adminRoleLogin.status());
        mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", "Bearer " + adminRoleLogin.accessToken()))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/admin/tenant/membership-audit")
                        .header("Authorization", "Bearer " + adminRoleLogin.accessToken()))
                .andExpect(status().isOk());
    }

    @Test
    void roleAssignmentsRequireAnUndeletedUserWithActiveMembership() throws Exception {
        UserEntity admin = createUser("role-lifecycle-admin-password", UserRole.ADMIN);
        UserEntity target = createUser("role-lifecycle-target-password");
        String adminToken = tokenFor(admin);
        String targetPath = "/api/v1/users/" + target.getId() + "/roles";

        mockMvc.perform(delete("/api/v1/admin/tenant/members/{userId}", target.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        mockMvc.perform(get(targetPath)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.httpCode").value(404))
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error")
                        .value("User not found or has no active organization membership"));

        mockMvc.perform(put(targetPath)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roles\":[\"ADMIN\"]}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.httpCode").value(404))
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error")
                        .value("User not found or has no active organization membership"));
        assertEquals("USER", assignedRoleKey(target.getId()));

        mockMvc.perform(post(
                        "/api/v1/admin/tenant/members/{userId}/reactivate",
                        target.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
        mockMvc.perform(get(targetPath)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0]").value("USER"));

        mockMvc.perform(delete("/api/v1/users/{userId}", target.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.roles").isEmpty());

        mockMvc.perform(get(targetPath)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.httpCode").value(404))
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error")
                        .value("User not found or has no active organization membership"));
        mockMvc.perform(put(targetPath)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roles\":[\"ADMIN\"]}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.httpCode").value(404))
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error")
                        .value("User not found or has no active organization membership"));
        assertEquals("USER", assignedRoleKey(target.getId()));
    }

    @Test
    void tenantAndPlatformRoleAuditsAreSeparateAndCaptureStateChanges() throws Exception {
        UserEntity admin = createUser("role-audit-admin-password", UserRole.ADMIN);
        grantPlatformAdministration(admin);
        String adminToken = tokenFor(admin);
        UserEntity target = createUser("role-audit-target-password");
        String targetToken = tokenFor(target);
        String roleKey = "AUDIT_READER_" + UUID.randomUUID().toString()
                .replace("-", "").substring(0, 10).toUpperCase();
        createdRoleKeys.add(roleKey);

        mockMvc.perform(get("/api/v1/admin/role-audit")
                        .header("Authorization", "Bearer " + targetToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/platform/role-audit")
                        .header("Authorization", "Bearer " + targetToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/admin/role-audit?page=0&size=1")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].eventType")
                        .value("USER_ROLE_ASSIGNMENT_INITIALIZED"))
                .andExpect(jsonPath("$.data[0].actorType").value("SYSTEM"))
                .andExpect(jsonPath("$.data[0].actorUserId")
                        .value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.data[0].targetUserId").value(target.getId().toString()))
                .andExpect(jsonPath("$.size").value(1))
                .andExpect(jsonPath("$.totalElements").isNumber())
                .andExpect(jsonPath("$.hasNext").value(true));

        String createRoleRequest = """
                {
                  "key": "%s",
                  "displayName": "Audit reader",
                  "description": "Role audit integration test",
                  "permissions": ["users:read"]
                }
                """.formatted(roleKey);
        mockMvc.perform(post("/api/v1/roles")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createRoleRequest))
                .andExpect(status().isCreated());

        mockMvc.perform(put("/api/v1/users/{userId}/roles", target.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roles\":[\"" + roleKey + "\"]}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/admin/role-audit?page=0&size=100")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].eventType")
                        .value("USER_ROLE_ASSIGNMENT_REPLACED"))
                .andExpect(jsonPath("$.data[0].actorType").value("USER"))
                .andExpect(jsonPath("$.data[0].actorUserId").value(admin.getId().toString()))
                .andExpect(jsonPath("$.data[0].targetUserId").value(target.getId().toString()))
                .andExpect(jsonPath("$.data[0].beforeState")
                        .value(org.hamcrest.Matchers.contains("USER")))
                .andExpect(jsonPath("$.data[0].afterState")
                        .value(org.hamcrest.Matchers.containsInAnyOrder("USER", roleKey)));

        mockMvc.perform(get("/api/v1/admin/platform/role-audit?page=0&size=100")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].eventType").value("ROLE_CREATED"))
                .andExpect(jsonPath("$.data[0].actorUserId").value(admin.getId().toString()))
                .andExpect(jsonPath("$.data[0].roleKey").value(roleKey));

        String updateRoleRequest = """
                {
                  "key": "%s",
                  "displayName": "Updated audit reader",
                  "description": "Updated audit integration test",
                  "permissions": ["users:read"]
                }
                """.formatted(roleKey);
        mockMvc.perform(put("/api/v1/roles/{roleKey}", roleKey)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateRoleRequest))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/admin/platform/role-audit?page=0&size=100")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].eventType").value("ROLE_UPDATED"))
                .andExpect(jsonPath("$.data[0].actorUserId").value(admin.getId().toString()))
                .andExpect(jsonPath("$.data[0].roleKey").value(roleKey))
                .andExpect(jsonPath("$.data[0].beforeState.displayName").value("Audit reader"))
                .andExpect(jsonPath("$.data[0].afterState.displayName")
                        .value("Updated audit reader"));

        mockMvc.perform(delete("/api/v1/roles/{roleKey}", roleKey)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isConflict());
        assertEquals(
                1,
                jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM javara_user_role_assignments assignment "
                                + "JOIN javara_user_roles role ON role.id = assignment.role_id "
                                + "WHERE role.role_key = ? AND role.active = TRUE",
                        Integer.class,
                        roleKey));

        mockMvc.perform(put("/api/v1/users/{userId}/roles", target.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roles\":[\"USER\"]}"))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/v1/roles/{roleKey}", roleKey)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.httpCode").value(200))
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Role deleted successfully"))
                .andExpect(jsonPath("$.data").value(org.hamcrest.Matchers.nullValue()));
        assertEquals(
                1,
                jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM javara_user_roles "
                                + "WHERE role_key = ? AND active = FALSE "
                                + "AND deleted_at IS NOT NULL AND deleted_by = ?",
                        Integer.class,
                        roleKey,
                        admin.getId()));

        mockMvc.perform(get("/api/v1/roles")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].key")
                        .value(org.hamcrest.Matchers.not(
                                org.hamcrest.Matchers.hasItem(roleKey))));

        mockMvc.perform(get("/api/v1/admin/platform/role-audit?page=0&size=100")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].eventType").value("ROLE_DELETED"))
                .andExpect(jsonPath("$.data[0].actorUserId").value(admin.getId().toString()))
                .andExpect(jsonPath("$.data[0].roleKey").value(roleKey))
                .andExpect(jsonPath("$.data[0].beforeState.key").value(roleKey))
                .andExpect(jsonPath("$.data[0].afterState.active").value(false))
                .andExpect(jsonPath("$.data[0].afterState.deletedAt").isNotEmpty())
                .andExpect(jsonPath("$.data[0].afterState.deletedBy")
                        .value(admin.getId().toString()));

        mockMvc.perform(get("/api/v1/admin/role-audit?page=-1")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/admin/role-audit?size=101")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest());
    }

    @Test
    void tenantAdministratorCanSuspendAndReactivateMembershipWithoutChangingGlobalAccount() throws Exception {
        UserEntity admin = createUser("membership-admin-password", UserRole.ADMIN);
        UserEntity member = createUser("membership-member-password");
        String adminToken = tokenFor(admin);
        String memberToken = tokenFor(member);

        mockMvc.perform(delete("/api/v1/admin/tenant/members/{userId}", member.getId())
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value("SUSPENDED"));
        mockMvc.perform(get("/api/v1/auth/mfa")
                .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/tenant/membership-audit")
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].eventType").value("MEMBERSHIP_SUSPENDED"))
                .andExpect(jsonPath("$.data[0].actorUserId").value(admin.getId().toString()))
                .andExpect(jsonPath("$.data[0].targetUserId").value(member.getId().toString()))
                .andExpect(jsonPath("$.data[0].beforeState.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data[0].afterState.status").value("SUSPENDED"));

        mockMvc.perform(post(
                        "/api/v1/admin/tenant/members/{userId}/reactivate",
                        member.getId())
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value("ACTIVE"));
        mockMvc.perform(get("/api/v1/auth/mfa")
                .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk());
    }

    @Test
    void accountStatusChangeImmediatelyInvalidatesCachedAuthorities() {
        UserEntity user = createUser("authorization-cache-status-password");

        assertTrue(userRoleService.rolesForUser(user.getId()).contains("USER"));

        var updateResult = userService.updateUser(
                user.getId(),
                new UserUpdateRequest(null, false));

        assertEquals(HttpStatus.OK, updateResult.status());
        assertTrue(userRoleService.rolesForUser(user.getId()).isEmpty());
    }

    // Verifies that a USER can access their own route but cannot access another user's route.
    @Test
    void ordinaryUserCanOnlyReadTheirOwnUserId() throws Exception {
        UUID ownId = UUID.randomUUID();
        UUID otherId = UUID.randomUUID();
        String token = tokenFor(ownId);

        mockMvc.perform(get("/api/v1/users/" + ownId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/users/" + otherId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    // Verifies that an invalid access header does not block the public refresh-token flow.
    @Test
    void refreshEndpointIgnoresAnInvalidAccessTokenHeader() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/refresh")
                        .header("Authorization", "Bearer invalid-access-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"invalid-refresh-token\"}"))
                .andExpect(status().isUnauthorized())
                .andReturn();

        org.junit.jupiter.api.Assertions.assertTrue(result.getResponse().getContentAsString()
                .contains("Refresh token is invalid or expired"));
    }

    @Test
    void logoutInvalidatesAnAlreadyIssuedAccessToken() throws Exception {
        UserEntity user = createUser("logout-password");
        AuthServiceResult login = authService.login(
                new LoginRequest(user.getEmail(), "logout-password"));
        assertEquals(HttpStatus.OK, login.status());

        mockMvc.perform(get("/api/v1/users/" + user.getId())
                        .header("Authorization", "Bearer " + login.accessToken()))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + login.refreshToken() + "\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/users/" + user.getId())
                        .header("Authorization", "Bearer " + login.accessToken()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void logoutWithRotatedRefreshTokenInvalidatesTheWholeSession() throws Exception {
        UserEntity user = createUser("rotated-logout-password");
        AuthServiceResult login = authService.login(
                new LoginRequest(user.getEmail(), "rotated-logout-password"));
        AuthServiceResult refreshed = authService.refresh(login.refreshToken());
        assertEquals(HttpStatus.OK, refreshed.status());

        mockMvc.perform(post("/api/v1/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + login.refreshToken() + "\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/users/" + user.getId())
                        .header("Authorization", "Bearer " + login.accessToken()))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/users/" + user.getId())
                        .header("Authorization", "Bearer " + refreshed.accessToken()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void disablingAnAccountInvalidatesItsExistingAccessToken() throws Exception {
        UserEntity user = createUser("disable-password");
        AuthServiceResult login = authService.login(
                new LoginRequest(user.getEmail(), "disable-password"));
        assertEquals(HttpStatus.OK, login.status());

        var updateResult = userService.updateUser(
                user.getId(),
                new UserUpdateRequest(null, false));
        assertEquals(HttpStatus.OK, updateResult.status());

        mockMvc.perform(get("/api/v1/users/" + user.getId())
                        .header("Authorization", "Bearer " + login.accessToken()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void inactiveUserCannotLoginThroughHttpAndCanLoginAfterReactivation() throws Exception {
        UserEntity admin = createUser("status-login-admin-password", UserRole.ADMIN);
        String adminToken = tokenFor(admin);
        String targetPassword = "status-login-target-password";
        UserEntity target = createUser(targetPassword);
        String targetPath = "/api/v1/users/" + target.getId();
        String loginRequest = """
                {"email":"%s","password":"%s"}
                """.formatted(target.getEmail(), targetPassword);

        mockMvc.perform(put(targetPath)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isActive\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isActive").value(false));

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginRequest))
                .andExpect(status().isUnauthorized());

        assertEquals(
                0L,
                jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM javara_user_sessions WHERE user_id = ?",
                        Long.class,
                        target.getId()));
        assertTrue(refreshTokenRepository
                .findByUserIdAndRevokedAtIsNull(target.getId()).isEmpty());

        mockMvc.perform(put(targetPath)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isActive\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isActive").value(true));

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginRequest))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.refreshToken").isNotEmpty());

        assertEquals(
                1L,
                jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM javara_user_sessions WHERE user_id = ?",
                        Long.class,
                        target.getId()));
        assertEquals(
                1,
                refreshTokenRepository.findByUserIdAndRevokedAtIsNull(target.getId()).size());
    }

    @Test
    void userCanReauthenticateToListAndTerminateASession() throws Exception {
        UserEntity user = createUser("session-password");
        AuthServiceResult firstLogin = authService.login(
                new LoginRequest(user.getEmail(), "session-password"));
        AuthServiceResult secondLogin = authService.login(
                new LoginRequest(user.getEmail(), "session-password"));
        UUID firstSessionId = UUID.fromString(
                jwtDecoder.decode(firstLogin.accessToken()).getClaimAsString("sid"));

        MvcResult sessions = mockMvc.perform(get("/api/v1/auth/sessions")
                        .header("Authorization", "Bearer " + secondLogin.accessToken()))
                .andExpect(status().isOk())
                .andReturn();
        org.junit.jupiter.api.Assertions.assertTrue(
                sessions.getResponse().getContentAsString().contains("\"current\":true"));

        mockMvc.perform(post("/api/v1/auth/sessions/" + firstSessionId + "/terminate")
                        .header("Authorization", "Bearer " + secondLogin.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"wrong-password\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/users/" + user.getId())
                        .header("Authorization", "Bearer " + firstLogin.accessToken()))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/auth/sessions/" + firstSessionId + "/terminate")
                        .header("Authorization", "Bearer " + secondLogin.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"session-password\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/users/" + user.getId())
                        .header("Authorization", "Bearer " + firstLogin.accessToken()))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/users/" + user.getId())
                        .header("Authorization", "Bearer " + secondLogin.accessToken()))
                .andExpect(status().isOk());
    }

    @Test
    void terminateAllRequiresReauthenticationAndRevokesEverySession() throws Exception {
        UserEntity user = createUser("terminate-all-password");
        AuthServiceResult firstLogin = authService.login(
                        new LoginRequest(user.getEmail(), "terminate-all-password"));
        AuthServiceResult secondLogin = authService.login(
                        new LoginRequest(user.getEmail(), "terminate-all-password"));

        mockMvc.perform(post("/api/v1/auth/sessions/terminate-all")
                                .header("Authorization", "Bearer " + secondLogin.accessToken())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"currentPassword\":\"wrong-password\"}"))
                        .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/users/" + user.getId())
                                .header("Authorization", "Bearer " + firstLogin.accessToken()))
                        .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/auth/sessions/terminate-all")
                                .header("Authorization", "Bearer " + secondLogin.accessToken())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"currentPassword\":\"terminate-all-password\"}"))
                        .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/users/" + user.getId())
                                .header("Authorization", "Bearer " + firstLogin.accessToken()))
                        .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/users/" + user.getId())
                                .header("Authorization", "Bearer " + secondLogin.accessToken()))
                        .andExpect(status().isUnauthorized());
        assertTrue(refreshTokenRepository
                        .findByUserIdAndRevokedAtIsNull(user.getId())
                        .isEmpty());
    }

    @Test
    void replayedRefreshTokenRevokesSessionAndReplacementToken() throws Exception {
        UserEntity user = createUser("refresh-replay-password");
        AuthServiceResult initialLogin = authService.login(
                        new LoginRequest(user.getEmail(), "refresh-replay-password"));
        AuthServiceResult refreshed = authService.refresh(initialLogin.refreshToken());
        assertEquals(HttpStatus.OK, refreshed.status());

        mockMvc.perform(post("/api/v1/auth/refresh")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"refreshToken\":\"" + initialLogin.refreshToken() + "\"}"))
                        .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/users/" + user.getId())
                                .header("Authorization", "Bearer " + initialLogin.accessToken()))
                        .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/users/" + user.getId())
                                .header("Authorization", "Bearer " + refreshed.accessToken()))
                        .andExpect(status().isUnauthorized());
        assertTrue(refreshTokenRepository
                        .findByUserIdAndRevokedAtIsNull(user.getId())
                        .isEmpty());
    }

    @Test
    void unauthenticatedRequestToProtectedSessionListIsDeniedWithoutChangingSessionState()
            throws Exception {
        List<Map<String, Object>> sessionsBefore = jdbcTemplate.queryForList("""
                SELECT id, user_id, started_at, last_activity_at, expires_at,
                       authentication_methods, revoked_at, created_at
                FROM javara_user_sessions
                ORDER BY id
                """);
        List<Map<String, Object>> refreshTokensBefore = jdbcTemplate.queryForList("""
                SELECT token_hash, session_id, expires_at, created_at, revoked_at
                FROM javara_refresh_tokens
                ORDER BY token_hash
                """);

        mockMvc.perform(get("/api/v1/auth/sessions"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.httpCode").value(401))
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error").value("Authentication is required"));

        assertEquals(sessionsBefore, jdbcTemplate.queryForList("""
                SELECT id, user_id, started_at, last_activity_at, expires_at,
                       authentication_methods, revoked_at, created_at
                FROM javara_user_sessions
                ORDER BY id
                """));
        assertEquals(refreshTokensBefore, jdbcTemplate.queryForList("""
                SELECT token_hash, session_id, expires_at, created_at, revoked_at
                FROM javara_refresh_tokens
                ORDER BY token_hash
                """));
    }

    @Test
    void administratorCanReauthenticateToTerminateAnotherUsersSessions() throws Exception {
        UserEntity admin = createUser("admin-session-password", UserRole.ADMIN);
        UserEntity user = createUser("target-session-password");
        AuthServiceResult adminLogin = authService.login(
                new LoginRequest(admin.getEmail(), "admin-session-password"));
        AuthServiceResult userLogin = authService.login(
                new LoginRequest(user.getEmail(), "target-session-password"));

        mockMvc.perform(post(
                        "/api/v1/admin/users/" + user.getId() + "/sessions/terminate")
                        .header("Authorization", "Bearer " + adminLogin.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"admin-session-password\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/users/" + user.getId())
                        .header("Authorization", "Bearer " + userLogin.accessToken()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void userMustReauthenticateToChangePasswordAndAllExistingSessionsAreRevoked()
            throws Exception {
        UserEntity user = createUser("old-password-123");
        AuthServiceResult login = authService.login(
                new LoginRequest(user.getEmail(), "old-password-123"));
        assertEquals(HttpStatus.OK, login.status());

        mockMvc.perform(post("/api/v1/auth/password/change")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"old-password-123\","
                                + "\"newPassword\":\"new-password-123\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/auth/password/change")
                        .header("Authorization", "Bearer " + login.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"incorrect-password\","
                                + "\"newPassword\":\"new-password-123\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/auth/password/change")
                        .header("Authorization", "Bearer " + login.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"old-password-123\","
                                + "\"newPassword\":\"new-password-123\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/users/" + user.getId())
                        .header("Authorization", "Bearer " + login.accessToken()))
                .andExpect(status().isUnauthorized());
        assertEquals(HttpStatus.UNAUTHORIZED, authService.login(
                new LoginRequest(user.getEmail(), "old-password-123")).status());
        assertEquals(HttpStatus.OK, authService.login(
                new LoginRequest(user.getEmail(), "new-password-123")).status());
    }

    @Test
    void userUpdateEndpointCannotChangePassword(CapturedOutput output) throws Exception {
        UserEntity user = createUser("unchanged-password");
        AuthServiceResult login = authService.login(
                new LoginRequest(user.getEmail(), "unchanged-password"));

        MvcResult result = mockMvc.perform(put("/api/v1/users/" + user.getId())
                        .header("Authorization", "Bearer " + login.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + user.getEmail()
                                + "\",\"password\":\"unverified-new-password\","
                                + "\"isActive\":true}"))
                .andExpect(status().isBadRequest())
                .andReturn();

        String responseBody = result.getResponse().getContentAsString();
        org.junit.jupiter.api.Assertions.assertFalse(
                responseBody.contains("unverified-new-password"));
        org.junit.jupiter.api.Assertions.assertTrue(
                responseBody.contains("dedicated password-change endpoint"));
        org.junit.jupiter.api.Assertions.assertFalse(
                output.getAll().contains("unverified-new-password"));

        assertEquals(HttpStatus.OK, authService.login(
                new LoginRequest(user.getEmail(), "unchanged-password")).status());
        assertEquals(HttpStatus.UNAUTHORIZED, authService.login(
                new LoginRequest(user.getEmail(), "unverified-new-password")).status());
    }

    private UserEntity createUser(String password) {
        return createUser(password, UserRole.USER);
    }

    private void grantPlatformAdministration(UserEntity user) {
        jdbcTemplate.update(
                """
                INSERT INTO javara_platform_administrators (user_id)
                VALUES (?)
                ON CONFLICT (user_id) DO NOTHING
                """,
                user.getId());
    }

    private UserEntity createUser(String password, UserRole role) {
        UserEntity user = new UserEntity();
        user.setId(UUID.randomUUID());
        user.setEmail("session-" + user.getId() + "@example.com");
        user.setPassword(passwordHashService.encode(password));
        user.setIsActive(true);
        userRepository.saveAndFlush(user);
        userRoleService.assignInitialRoles(user.getId(), List.of(role.name()));
        createdUserIds.add(user.getId());
        return user;
    }

    private String tokenFor(UUID userId) {
        UserEntity user = new UserEntity();
        user.setId(userId);
        user.setEmail("authorization-" + userId + "@example.com");
        return tokenFor(user);
    }

    private String tokenFor(UserEntity user) {
        return tokenFor(user, UserRole.USER);
    }

    private Set<String> authorizationCacheKeys(UUID userId) {
        Set<String> keys = redisTemplate.keys(
                "javara:authorization:v1:tenant:*:user:" + userId);
        return keys == null ? Set.of() : keys;
    }

    private void clearAuthorizationCache(UUID userId) {
        Set<String> keys = authorizationCacheKeys(userId);
        if (!keys.isEmpty()) {
            redisTemplate.delete(keys);
        }
    }

    private String assignedRoleKey(UUID userId) {
        return jdbcTemplate.queryForObject(
                """
                SELECT role.role_key
                FROM javara_user_role_assignments assignment
                JOIN javara_user_roles role ON role.id = assignment.role_id
                WHERE assignment.user_id = ?
                """,
                String.class,
                userId);
    }

    private String tokenFor(UserEntity user, UserRole role) {
        if (!createdUserIds.contains(user.getId())) {
            createdUserIds.add(user.getId());
        }
        return SessionTokenTestSupport.issueAccessToken(
                user,
                userRepository,
                userRoleService,
                userSessionRepository,
                refreshTokenRepository,
                accessTokenService,
                passwordHashService,
                List.of(role.name()));
    }
}
