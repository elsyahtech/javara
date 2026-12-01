package com.elsyah.tech.javara.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.AfterEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationContext;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import com.elsyah.tech.javara.middleware.security.ExternalIdpProperties;
import com.elsyah.tech.javara.middleware.security.ExternalIdpJwtAuthenticationConverter;
import com.elsyah.tech.javara.middleware.security.MfaProperties;
import com.elsyah.tech.javara.middleware.tenancy.TenantContextHolder;
import com.elsyah.tech.javara.middleware.tenancy.TenantContextFilter;
import com.elsyah.tech.javara.request.user.RoleRequest;
import com.elsyah.tech.javara.service.tenancy.ExternalIdpInvitationService;
import com.elsyah.tech.javara.service.user.ExternalIdentityService;
import com.elsyah.tech.javara.service.user.UserRoleService;
import com.elsyah.tech.javara.exception.ApiException;
import com.elsyah.tech.javara.testsupport.PostgresRedisTestSupport;

@SpringBootTest(properties = {
    "app.features.auth-api=false",
    "app.features.resource-server=true",
    "app.features.identity-management=true",
    "app.features.rate-limiting=false",
    "app.security.service-auth.enabled=false",
    "app.security.external-idp.enabled=true",
    "app.security.external-idp.providers[0].id=test-idp",
    "app.security.external-idp.providers[0].issuer-uri=https://issuer.example/tenant",
    "app.security.external-idp.providers[0].jwk-set-uri=http://127.0.0.1:1/jwks",
    "app.security.external-idp.providers[0].audiences[0]=javara-api",
    "app.security.external-idp.providers[1].id=invitation-idp",
    "app.security.external-idp.providers[1].issuer-uri=https://invitation.example/tenant",
    "app.security.external-idp.providers[1].jwk-set-uri=http://127.0.0.1:1/jwks",
    "app.security.external-idp.providers[1].audiences[0]=javara-api",
    "app.security.external-idp.providers[1].provisioning-mode=INVITATION",
    "app.security.external-idp.bootstrap-admin.enabled=true",
    "app.security.external-idp.bootstrap-admin.issuer-uri=https://issuer.example/tenant",
    "app.security.external-idp.bootstrap-admin.subject=bootstrap-subject",
    "app.security.external-idp.bootstrap-admin.email=external-admin@example.com",
    "app.security.external-idp.bootstrap-admin.tenant-key=default",
    "app.security.jwt.signing-key=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
    "app.security.jwt.transport=BEARER",
    "app.security.bootstrap-admin.enabled=false",
    "app.tenancy.mode=SHARED",
    "spring.flyway.schemas=javara_external_idp_auth_test",
    "spring.flyway.default-schema=javara_external_idp_auth_test",
    "spring.datasource.hikari.connection-init-sql=CREATE SCHEMA IF NOT EXISTS javara_external_idp_auth_test; SET search_path TO javara_external_idp_auth_test"
})
@AutoConfigureMockMvc
class ExternalIdpAuthenticationIntegrationTests extends PostgresRedisTestSupport {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ApplicationContext applicationContext;

    @Autowired
    private RequestMappingHandlerMapping requestMappingHandlerMapping;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ExternalIdentityService externalIdentityService;

    @Autowired
    private ExternalIdpJwtAuthenticationConverter externalIdpJwtAuthenticationConverter;

    @Autowired
    private UserRoleService userRoleService;

    @Autowired
    private ExternalIdpInvitationService externalIdpInvitationService;

    @MockitoBean
    private JwtDecoder externalIdpJwtDecoder;

    private final List<UUID> tenantIdsToCleanUp = new ArrayList<>();
    private final List<UUID> userIdsToCleanUp = new ArrayList<>();
    private final List<String> roleKeysToCleanUp = new ArrayList<>();

    @AfterEach
    void cleanUpTenantAuthorizationFixture() {
        TenantContextHolder.clear();
        userIdsToCleanUp.forEach(userId ->
                jdbcTemplate.update("DELETE FROM javara_users WHERE id = ?", userId));
        roleKeysToCleanUp.forEach(roleKey -> {
            jdbcTemplate.update(
                    "DELETE FROM javara_user_role_details WHERE role_id = "
                            + "(SELECT id FROM javara_user_roles WHERE role_key = ?)",
                    roleKey);
            jdbcTemplate.update("DELETE FROM javara_user_roles WHERE role_key = ?", roleKey);
        });
        jdbcTemplate.update(
                "DELETE FROM javara_permissions WHERE permission_key = 'platform:roles:manage'");
        tenantIdsToCleanUp.forEach(tenantId -> {
            jdbcTemplate.update(
                    "DELETE FROM javara_role_audit_events WHERE tenant_id = ?", tenantId);
            jdbcTemplate.update(
                    "DELETE FROM javara_tenant_membership_audit_events WHERE tenant_id = ?",
                    tenantId);
            jdbcTemplate.update("DELETE FROM javara_tenants WHERE id = ?", tenantId);
        });
        userIdsToCleanUp.clear();
        tenantIdsToCleanUp.clear();
        roleKeysToCleanUp.clear();
    }

    @Test
    void enablesConfiguredExternalJwtValidationWithoutLocalTokenIssuance() throws Exception {
        assertThat(applicationContext.getBean(JwtDecoder.class)).isNotNull();
        assertThat(applicationContext.getBeansOfType(JwtEncoder.class)).isEmpty();
        assertThat(applicationContext.getBean(ExternalIdpProperties.class).providers())
                .extracting(ExternalIdpProperties.Provider::id)
                .containsExactly("test-idp", "invitation-idp");
        assertThat(applicationContext.getBeansOfType(MfaProperties.class)).isEmpty();
        assertThat(jdbcTemplate.queryForObject(
                        """
                        SELECT count(*)
                        FROM javara_external_identities identity
                        JOIN javara_users user_record ON user_record.id = identity.user_id
                        WHERE identity.issuer_uri = ?
                          AND identity.subject = ?
                          AND user_record.email = ?
                          AND user_record.authentication_source = 'EXTERNAL'
                          AND user_record.password IS NULL
                        """,
                        Integer.class,
                        "https://issuer.example/tenant",
                        "bootstrap-subject",
                        "external-admin@example.com"))
                .isEqualTo(1);
        java.util.UUID adminUserId = jdbcTemplate.queryForObject(
                "SELECT id FROM javara_users WHERE email = ?",
                java.util.UUID.class,
                "external-admin@example.com");
        boolean alreadyPlatformAdmin = Boolean.TRUE.equals(jdbcTemplate.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM javara_platform_administrators WHERE user_id = ?)",
                Boolean.class,
                adminUserId));
        if (!alreadyPlatformAdmin) {
            jdbcTemplate.update(
                    "INSERT INTO javara_platform_administrators (user_id) VALUES (?)",
                    adminUserId);
        }
        TenantContextHolder.set(new TenantContextHolder.TenantContext(
                defaultTenantId(), "default"));
        try {
            var originalLink = externalIdentityService.listForUser(adminUserId).getFirst();
            externalIdentityService.revoke(originalLink.id(), adminUserId);
            assertThat(externalIdentityService.listForUser(adminUserId).getFirst().revokedAt())
                    .isNotNull();
            externalIdentityService.link(
                    adminUserId,
                    "https://issuer.example/tenant",
                    "bootstrap-subject",
                    adminUserId);
            assertThat(externalIdentityService.listForUser(adminUserId))
                    .hasSize(2)
                    .anySatisfy(link -> assertThat(link.revokedAt()).isNull())
                    .anySatisfy(link -> assertThat(link.revokedAt()).isNotNull());
        } finally {
            TenantContextHolder.clear();
            if (!alreadyPlatformAdmin) {
                jdbcTemplate.update(
                        "DELETE FROM javara_platform_administrators WHERE user_id = ?",
                        adminUserId);
            }
        }

        Set<String> routes = requestMappingHandlerMapping.getHandlerMethods()
                .keySet()
                .stream()
                .flatMap(mapping -> mapping.getPatternValues().stream())
                .collect(Collectors.toSet());
        assertThat(routes)
                .contains(
                        "/api/v1/users",
                        "/api/v1/external-identities",
                        "/api/v1/external/invitations",
                        "/api/v1/external/invitations/accept");
        assertThat(routes).anyMatch(path -> path.startsWith("/api/v1/users/{id:"));
        assertThat(requestMappingHandlerMapping.getHandlerMethods().keySet())
        .noneMatch(mapping -> mapping.getPatternValues().contains("/api/v1/users")
                && mapping.getMethodsCondition().getMethods().contains(RequestMethod.POST));
        assertThat(routes).doesNotContain("/api/v1/auth/login");

        mockMvc.perform(post("/api/v1/auth/login")
                        .header(TenantContextFilter.TENANT_HEADER, "default"))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/users")
                        .header(TenantContextFilter.TENANT_HEADER, "default"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/external-identities")
                        .header(TenantContextFilter.TENANT_HEADER, "default")
                        .param("userId", "00000000-0000-0000-0000-000000000001"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/external/invitations/accept")
                        .contentType("application/json")
                        .content("{\"token\":\"single-use-token\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void requiresAnExplicitTenantMembershipForLinkedExternalIdentities() {
        UUID userId = jdbcTemplate.queryForObject(
                "SELECT id FROM javara_users WHERE email = ?",
                UUID.class,
                "external-admin@example.com");
        TenantContextHolder.set(new TenantContextHolder.TenantContext(
                defaultTenantId(), "default"));
        try {
            assertThat(externalIdentityService.resolveUserId(
                            "https://issuer.example/tenant", "bootstrap-subject"))
                    .isEqualTo(userId);
        } finally {
            TenantContextHolder.clear();
        }

        UUID otherTenantId = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO javara_tenants (id, tenant_key, display_name) VALUES (?, ?, ?)",
                otherTenantId,
                "other-" + otherTenantId.toString().substring(0, 8),
                "Other tenant");
        tenantIdsToCleanUp.add(otherTenantId);
        TenantContextHolder.set(
                new TenantContextHolder.TenantContext(otherTenantId, "other-tenant"));
        try {
            org.junit.jupiter.api.Assertions.assertThrows(
                    BadCredentialsException.class,
                    () -> externalIdentityService.resolveUserId(
                            "https://issuer.example/tenant", "bootstrap-subject"));
        } finally {
            TenantContextHolder.clear();
        }

    }

    @Test
    void tenantRoleCannotAcquirePlatformRoleManagementAuthority() throws Exception {
        TestTenant tenant = createTenant("platform-boundary");
        String tenantAdminSubject = "tenant-admin-" + UUID.randomUUID();
        String tenantAdminEmail = tenantAdminSubject + "@example.com";
        String platformAdminSubject = "platform-admin-" + UUID.randomUUID();
        String platformAdminEmail = platformAdminSubject + "@example.com";

        UUID bootstrapAdminId = jdbcTemplate.queryForObject(
                "SELECT id FROM javara_users WHERE email = ?",
                UUID.class,
                "external-admin@example.com");
        userRoleService.assignInitialRoles(
                bootstrapAdminId, tenant.id(), List.of("TENANT_ADMIN"), bootstrapAdminId);
        TenantContextHolder.set(
                new TenantContextHolder.TenantContext(tenant.id(), tenant.key()));
        UUID tenantAdminId;
        UUID platformAdminId;
        try {
            tenantAdminId = externalIdentityService.provision(
                    "https://issuer.example/tenant",
                    tenantAdminSubject,
                    tenantAdminEmail,
                    List.of("TENANT_ADMIN"),
                    bootstrapAdminId);
            userIdsToCleanUp.add(tenantAdminId);
            platformAdminId = externalIdentityService.provision(
                    "https://issuer.example/tenant",
                    platformAdminSubject,
                    platformAdminEmail,
                    List.of("TENANT_ADMIN"),
                    bootstrapAdminId);
            userIdsToCleanUp.add(platformAdminId);
        } finally {
            TenantContextHolder.clear();
        }

        jdbcTemplate.update(
                "INSERT INTO javara_platform_administrators (user_id) VALUES (?)",
                platformAdminId);
        jdbcTemplate.update(
                """
                INSERT INTO javara_permissions (permission_key, description)
                VALUES ('platform:roles:manage', 'Platform-only role administration')
                ON CONFLICT (permission_key) DO NOTHING
                """);

        String legacyRoleKey = "LEGACY_PLATFORM_" + UUID.randomUUID().toString()
                .replace("-", "").substring(0, 12).toUpperCase();
        UUID legacyRoleId = jdbcTemplate.queryForObject(
                """
                INSERT INTO javara_user_roles (role_key, display_name, description)
                VALUES (?, 'Legacy platform role', 'Simulates a previously stored role')
                RETURNING id
                """,
                UUID.class,
                legacyRoleKey);
        roleKeysToCleanUp.add(legacyRoleKey);
        jdbcTemplate.update(
                """
                INSERT INTO javara_user_role_details (role_id, permission_key)
                VALUES (?, 'platform:roles:manage')
                """,
                legacyRoleId);
        jdbcTemplate.update(
                """
                INSERT INTO javara_user_role_assignments (user_id, tenant_id, role_id)
                VALUES (?, ?, ?)
                """,
                tenantAdminId,
                tenant.id(),
                legacyRoleId);
        jdbcTemplate.update(
                """
                UPDATE javara_tenant_memberships
                SET authorization_revision = authorization_revision + 1
                WHERE user_id = ? AND tenant_id = ?
                """,
                tenantAdminId,
                tenant.id());

        Jwt tenantAdminJwt = externalJwt(tenantAdminSubject, "tenant-admin-token");
        Jwt platformAdminJwt = externalJwt(platformAdminSubject, "platform-admin-token");
        when(externalIdpJwtDecoder.decode("tenant-admin-token")).thenReturn(tenantAdminJwt);
        when(externalIdpJwtDecoder.decode("platform-admin-token")).thenReturn(platformAdminJwt);

        mockMvc.perform(get("/api/v1/roles")
                        .header("Authorization", "Bearer tenant-admin-token")
                        .header(TenantContextFilter.TENANT_HEADER, tenant.key()))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/roles")
                        .header("Authorization", "Bearer platform-admin-token")
                        .header(TenantContextFilter.TENANT_HEADER, tenant.key()))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/roles")
                        .header("Authorization", "Bearer platform-admin-token")
                        .header(TenantContextFilter.TENANT_HEADER, tenant.key())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "key": "FORGED_PLATFORM_ROLE",
                                  "displayName": "Forged platform role",
                                  "description": "Must remain platform-only",
                                  "permissions": ["platform:roles:manage"]
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void sameExternalJwtClaimDoesNotCarryTenantAdminAuthorityIntoAnotherTenant()
            throws Exception {
        TestTenant tenantA = createTenant("tenant-a");
        TestTenant tenantB = createTenant("tenant-b");
        String subject = "cross-tenant-authority-subject";
        String email = "cross-tenant-authority@example.com";
        TenantContextHolder.set(
                new TenantContextHolder.TenantContext(tenantA.id(), tenantA.key()));
        UUID userId;
        try {
            userId = externalIdentityService.provision(
                    "https://issuer.example/tenant",
                    subject,
                    email,
                    List.of("USER"),
                    null);
            userIdsToCleanUp.add(userId);
        } finally {
            TenantContextHolder.clear();
        }

        jdbcTemplate.update(
                """
                INSERT INTO javara_user_role_assignments (user_id, tenant_id, role_id)
                SELECT ?, ?, role.id
                FROM javara_user_roles role
                WHERE role.role_key = 'ADMIN'
                """,
                userId,
                tenantA.id());
        jdbcTemplate.update(
                """
                UPDATE javara_tenant_memberships
                SET authorization_revision = authorization_revision + 1
                WHERE user_id = ? AND tenant_id = ?
                """,
                userId,
                tenantA.id());
        userRoleService.assignInitialRoles(userId, tenantB.id(), List.of("USER"));

        Jwt sameJwtWithAdminClaim = Jwt.withTokenValue("same-external-token")
                .header("alg", "RS256")
                .issuer("https://issuer.example/tenant")
                .subject(subject)
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(600))
                .claim("roles", List.of("tenant-admin"))
                .build();

        try {
            TenantContextHolder.set(
                    new TenantContextHolder.TenantContext(tenantA.id(), tenantA.key()));
            var tenantAAuthentication =
                    externalIdpJwtAuthenticationConverter.convert(sameJwtWithAdminClaim);
            assertThat(tenantAAuthentication.getAuthorities())
                    .extracting("authority")
                    .contains("users:manage");

            TenantContextHolder.set(
                    new TenantContextHolder.TenantContext(tenantB.id(), tenantB.key()));
            var tenantBAuthentication =
                    externalIdpJwtAuthenticationConverter.convert(sameJwtWithAdminClaim);
            assertThat(tenantBAuthentication.getAuthorities())
                    .extracting("authority")
                    .doesNotContain("users:manage")
                    .contains("auth:self");
            assertThat(tenantBAuthentication.getName()).isEqualTo(userId.toString());
        } finally {
            TenantContextHolder.clear();
        }

        when(externalIdpJwtDecoder.decode("same-external-token"))
                .thenReturn(sameJwtWithAdminClaim);
        mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", "Bearer same-external-token")
                        .header(TenantContextFilter.TENANT_HEADER, tenantA.key()))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", "Bearer same-external-token")
                        .header(TenantContextFilter.TENANT_HEADER, tenantB.key()))
                .andExpect(status().isForbidden());
    }

    @Test
    void tenantRoleAndPermissionChangesInvalidateSharedTenantAuthoritiesImmediately()
            throws Exception {
        TestTenant tenantA = createTenant("cache-a");
        TestTenant tenantB = createTenant("cache-b");
        String subject = "shared-cache-" + UUID.randomUUID();
        String email = subject + "@example.com";
        TenantContextHolder.set(
                new TenantContextHolder.TenantContext(tenantA.id(), tenantA.key()));
        UUID userId;
        try {
            userId = externalIdentityService.provision(
                    "https://issuer.example/tenant",
                    subject,
                    email,
                    List.of("USER"),
                    null);
            userIdsToCleanUp.add(userId);
        } finally {
            TenantContextHolder.clear();
        }
        userRoleService.assignInitialRoles(userId, tenantB.id(), List.of("USER"));

        String roleKey = "CACHE_MANAGER_" + UUID.randomUUID().toString()
                .replace("-", "").substring(0, 10).toUpperCase();
        UUID platformAdminId = jdbcTemplate.queryForObject(
                "SELECT id FROM javara_users WHERE email = ?",
                UUID.class,
                "external-admin@example.com");
        RoleRequest managingRole = new RoleRequest(
                roleKey, "Cache test manager", "Temporary role for tenant cache testing",
                List.of("users:read"));
        userRoleService.createRole(managingRole, platformAdminId);
        roleKeysToCleanUp.add(roleKey);

        TenantContextHolder.set(
                new TenantContextHolder.TenantContext(tenantA.id(), tenantA.key()));
        try {
            userRoleService.replaceUserRoles(userId, platformAdminId, List.of(roleKey));
            assertThat(userRoleService.authoritiesForUser(userId))
                    .extracting("authority")
                    .contains("users:read");
        } finally {
            TenantContextHolder.clear();
        }

        String token = "shared-cache-token";
        when(externalIdpJwtDecoder.decode(token)).thenReturn(externalJwt(subject, token));
        mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", "Bearer " + token)
                        .header(TenantContextFilter.TENANT_HEADER, tenantA.key()))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", "Bearer " + token)
                        .header(TenantContextFilter.TENANT_HEADER, tenantB.key()))
                .andExpect(status().isForbidden());

        userRoleService.updateRole(
                roleKey,
                new RoleRequest(
                        roleKey,
                        "Cache test manager",
                        "Permission removed after cache warmup",
                        List.of("auth:self")),
                platformAdminId);
        mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", "Bearer " + token)
                        .header(TenantContextFilter.TENANT_HEADER, tenantA.key()))
                .andExpect(status().isForbidden());

        userRoleService.updateRole(
                roleKey,
                new RoleRequest(
                        roleKey,
                        "Cache test manager",
                        "Permission restored before assignment revocation",
                        List.of("users:read")),
                platformAdminId);
        mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", "Bearer " + token)
                        .header(TenantContextFilter.TENANT_HEADER, tenantA.key()))
                .andExpect(status().isOk());

        TenantContextHolder.set(
                new TenantContextHolder.TenantContext(tenantA.id(), tenantA.key()));
        try {
            userRoleService.replaceUserRoles(userId, platformAdminId, List.of("USER"));
        } finally {
            TenantContextHolder.clear();
        }
        mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", "Bearer " + token)
                        .header(TenantContextFilter.TENANT_HEADER, tenantA.key()))
                .andExpect(status().isForbidden());
    }

    @Test
    void acceptsOnlyMatchingVerifiedInvitationAndRejectsReplay() throws Exception {
        String rawToken = "external-invitation-token";
        UUID tenantId = defaultTenantId();
        insertInvitation(
                tenantId,
                "invited-external@example.com",
                rawToken,
                "https://invitation.example/tenant",
                Instant.now().plusSeconds(600));

        org.junit.jupiter.api.Assertions.assertThrows(
                ApiException.class,
                () -> externalIdpInvitationService.accept(
                        rawToken,
                        jwt("https://invitation.example/tenant", "wrong@example.com", true)));
        org.junit.jupiter.api.Assertions.assertThrows(
                ApiException.class,
                () -> externalIdpInvitationService.accept(
                        rawToken,
                        jwt("https://invitation.example/tenant", "invited-external@example.com", false)));
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT accepted_at IS NULL FROM javara_tenant_invitations "
                                + "WHERE token_hash = ?",
                        Boolean.class,
                        hashToken(rawToken)))
                .isTrue();

        var accepted = externalIdpInvitationService.accept(
                rawToken,
                jwt(
                        "https://invitation.example/tenant",
                        "invited-external@example.com",
                        true));
        assertThat(accepted.email()).isEqualTo("invited-external@example.com");
        assertThat(jdbcTemplate.queryForObject(
                        """
                        SELECT count(*)
                        FROM javara_external_identities
                        WHERE issuer_uri = ? AND subject = ? AND revoked_at IS NULL
                        """,
                        Integer.class,
                        "https://invitation.example/tenant",
                        subjectFor("invited-external@example.com")))
                .isEqualTo(1);
        org.junit.jupiter.api.Assertions.assertThrows(
                ApiException.class,
                () -> externalIdpInvitationService.accept(
                        rawToken,
                        jwt(
                                "https://invitation.example/tenant",
                                "invited-external@example.com",
                                true)));
    }

    @Test
    void consumesConcurrentInvitationAcceptanceOnlyOnce() throws Exception {
        String rawToken = "concurrent-external-invitation-token";
        insertInvitation(
                defaultTenantId(),
                "race-external@example.com",
                rawToken,
                "https://invitation.example/tenant",
                Instant.now().plusSeconds(600));
        var jwt = jwt(
                "https://invitation.example/tenant",
                "race-external@example.com",
                true);
        var executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            var first = executor.submit(() -> acceptConcurrently(rawToken, jwt, ready, start));
            var second = executor.submit(() -> acceptConcurrently(rawToken, jwt, ready, start));
            ready.await();
            start.countDown();
            assertThat(List.of(first.get(), second.get()))
                    .containsExactlyInAnyOrder(true, false);
        } finally {
            executor.shutdownNow();
        }
    }

    private boolean acceptConcurrently(
            String rawToken, Jwt jwt, CountDownLatch ready, CountDownLatch start)
            throws InterruptedException {
        ready.countDown();
        start.await();
        try {
            externalIdpInvitationService.accept(rawToken, jwt);
            return true;
        } catch (ApiException exception) {
            return false;
        }
    }

    private UUID defaultTenantId() {
        return jdbcTemplate.queryForObject(
                "SELECT id FROM javara_tenants WHERE tenant_key = 'default'",
                UUID.class);
    }

    private TestTenant createTenant(String prefix) {
        String tenantKey = prefix + "-" + UUID.randomUUID().toString().substring(0, 8);
        UUID tenantId = jdbcTemplate.queryForObject(
                """
                INSERT INTO javara_tenants (tenant_key, display_name)
                VALUES (?, ?)
                RETURNING id
                """,
                UUID.class,
                tenantKey,
                prefix);
        tenantIdsToCleanUp.add(tenantId);
        return new TestTenant(tenantId, tenantKey);
    }

    private record TestTenant(UUID id, String key) {}

    private void insertInvitation(
            UUID tenantId, String email, String rawToken, String issuer, Instant expiresAt) {
        jdbcTemplate.update(
                """
                INSERT INTO javara_tenant_invitations
                    (tenant_id, email, token_hash, expires_at, role_key, external_issuer_uri)
                VALUES (?, ?, ?, ?, 'USER', ?)
                """,
                tenantId,
                email,
                hashToken(rawToken),
                java.sql.Timestamp.from(expiresAt),
                issuer);
    }

    private static Jwt jwt(String issuer, String email, boolean emailVerified) {
        Instant now = Instant.now();
        return Jwt.withTokenValue("verified-test-token")
                .header("alg", "RS256")
                .issuer(issuer)
                .subject(subjectFor(email))
                .issuedAt(now)
                .expiresAt(now.plusSeconds(600))
                .claim("email", email)
                .claim("email_verified", emailVerified)
                .build();
    }

    private static Jwt externalJwt(String subject, String tokenValue) {
        Instant now = Instant.now();
        return Jwt.withTokenValue(tokenValue)
                .header("alg", "RS256")
                .issuer("https://issuer.example/tenant")
                .subject(subject)
                .issuedAt(now)
                .expiresAt(now.plusSeconds(600))
                .claim("roles", List.of("tenant-admin"))
                .build();
    }

    private static String subjectFor(String email) {
        return email.substring(0, email.indexOf('@')) + "-subject";
    }

    private static String hashToken(String rawToken) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(rawToken.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }
}
