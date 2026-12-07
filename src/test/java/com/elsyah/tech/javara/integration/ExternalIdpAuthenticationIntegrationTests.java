package com.elsyah.tech.javara.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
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
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.mail.MailSendException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import com.elsyah.tech.javara.entity.user.AuthenticationSource;
import com.elsyah.tech.javara.entity.user.UserEntity;
import com.elsyah.tech.javara.middleware.security.ExternalIdpProperties;
import com.elsyah.tech.javara.middleware.security.ExternalIdpJwtAuthenticationConverter;
import com.elsyah.tech.javara.middleware.security.MfaProperties;
import com.elsyah.tech.javara.middleware.tenancy.TenantContextHolder;
import com.elsyah.tech.javara.middleware.tenancy.TenantContextFilter;
import com.elsyah.tech.javara.middleware.tenancy.TenantIdentityModel;
import com.elsyah.tech.javara.middleware.tenancy.TenantRegistrationPolicy;
import com.elsyah.tech.javara.repository.user.UserRepository;
import com.elsyah.tech.javara.request.user.RoleRequest;
import com.elsyah.tech.javara.request.tenancy.ExternalIdpInvitationRequest;
import com.elsyah.tech.javara.service.email.EmailDelivery;
import com.elsyah.tech.javara.service.email.EmailEventType;
import com.elsyah.tech.javara.service.email.EmailMessageEvent;
import com.elsyah.tech.javara.service.email.EmailNotificationService;
import com.elsyah.tech.javara.service.tenancy.ExternalIdpInvitationService;
import com.elsyah.tech.javara.service.user.ExternalIdentityService;
import com.elsyah.tech.javara.service.user.UserRoleService;
import com.elsyah.tech.javara.exception.ApiException;
import com.elsyah.tech.javara.testsupport.PostgresRedisTestSupport;

@SpringBootTest(properties = {
    "app.email.enabled=true",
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
    private ApplicationEventPublisher eventPublisher;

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

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @MockitoBean
    private JwtDecoder externalIdpJwtDecoder;

    @MockitoBean
    private EmailNotificationService emailNotificationService;

    @MockitoBean
    private EmailDelivery emailDelivery;

    private final List<UUID> tenantIdsToCleanUp = new ArrayList<>();
    private final List<UUID> userIdsToCleanUp = new ArrayList<>();
    private final List<String> roleKeysToCleanUp = new ArrayList<>();
    private boolean platformPermissionCreatedByTest;

    @AfterEach
    void cleanUpTenantAuthorizationFixture() {
        TenantContextHolder.clear();
        userIdsToCleanUp.forEach(userId ->
                jdbcTemplate.update("DELETE FROM javara_users WHERE id = ?", userId));
        roleKeysToCleanUp.forEach(roleKey -> {
            jdbcTemplate.update(
                    "DELETE FROM javara_platform_role_audit_events WHERE role_key = ?",
                    roleKey);
            jdbcTemplate.update(
                    "DELETE FROM javara_user_role_details WHERE role_id = "
                            + "(SELECT id FROM javara_user_roles WHERE role_key = ?)",
                    roleKey);
            jdbcTemplate.update("DELETE FROM javara_user_roles WHERE role_key = ?", roleKey);
        });
        if (platformPermissionCreatedByTest) {
            jdbcTemplate.update(
                    "DELETE FROM javara_permissions WHERE permission_key = 'platform:roles:manage'");
        }
        platformPermissionCreatedByTest = false;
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
                        "/api/v1/external/invitations/accept",
                        "/api/v1/external/invitations/recovery");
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
    void tenantLocalIdentityCannotResolveOutsideItsIdentityTenant() {
        TestTenant tenantA = createTenant("identity-scope-a", TenantIdentityModel.TENANT_LOCAL);
        TestTenant tenantB = createTenant("identity-scope-b", TenantIdentityModel.TENANT_LOCAL);
        String subject = "tenant-local-subject-" + UUID.randomUUID();
        UUID bootstrapAdminId = jdbcTemplate.queryForObject(
                "SELECT id FROM javara_users WHERE email = ?",
                UUID.class,
                "external-admin@example.com");
        userRoleService.assignInitialRoles(
                bootstrapAdminId, tenantA.id(), List.of("TENANT_ADMIN"), bootstrapAdminId);

        UUID userId;
        TenantContextHolder.set(
                new TenantContextHolder.TenantContext(tenantA.id(), tenantA.key()));
        try {
            userId = externalIdentityService.provision(
                    "https://issuer.example/tenant",
                    subject,
                    subject + "@example.com",
                    List.of("USER"),
                    bootstrapAdminId);
            userIdsToCleanUp.add(userId);
        } finally {
            TenantContextHolder.clear();
        }

        TenantContextHolder.set(
                new TenantContextHolder.TenantContext(tenantB.id(), tenantB.key()));
        try {
            org.junit.jupiter.api.Assertions.assertThrows(
                    BadCredentialsException.class,
                    () -> externalIdentityService.resolveUserId(
                            "https://issuer.example/tenant", subject));
        } finally {
            TenantContextHolder.clear();
        }
    }

    @Test
    void provisionRejectsDuplicateEmailAndUnauthorizedRolesAndRollsBackDuplicateIdentity() {
        TestTenant tenant = createTenant("provision-guards");
        UUID bootstrapAdminId = jdbcTemplate.queryForObject(
                "SELECT id FROM javara_users WHERE email = ?",
                UUID.class,
                "external-admin@example.com");
        userRoleService.assignInitialRoles(
                bootstrapAdminId, tenant.id(), List.of("TENANT_ADMIN"), bootstrapAdminId);
        String subject = "provision-subject-" + UUID.randomUUID();
        String email = subject + "@example.com";

        TenantContextHolder.set(
                new TenantContextHolder.TenantContext(tenant.id(), tenant.key()));
        try {
            UUID provisionedUserId = externalIdentityService.provision(
                    "https://issuer.example/tenant",
                    subject,
                    email,
                    List.of("USER"),
                    bootstrapAdminId);
            userIdsToCleanUp.add(provisionedUserId);

            ApiException duplicateEmail = org.junit.jupiter.api.Assertions.assertThrows(
                    ApiException.class,
                    () -> externalIdentityService.provision(
                            "https://issuer.example/tenant",
                            "different-" + subject,
                            email,
                            List.of("USER"),
                            bootstrapAdminId));
            assertThat(duplicateEmail.getHttpStatus())
                    .isEqualTo(org.springframework.http.HttpStatus.CONFLICT);

            ApiException unauthorizedRole = org.junit.jupiter.api.Assertions.assertThrows(
                    ApiException.class,
                    () -> externalIdentityService.provision(
                            "https://issuer.example/tenant",
                            "privileged-" + subject,
                            "privileged-" + email,
                            List.of("TENANT_ADMIN"),
                            provisionedUserId));
            assertThat(unauthorizedRole.getHttpStatus())
                    .isEqualTo(org.springframework.http.HttpStatus.FORBIDDEN);

            String duplicateIdentityEmail = "duplicate-identity-" + email;
            ApiException duplicateIdentity =
                    org.junit.jupiter.api.Assertions.assertThrows(
                            ApiException.class,
                            () -> externalIdentityService.provision(
                                    "https://issuer.example/tenant",
                                    subject,
                                    duplicateIdentityEmail,
                                    List.of("USER"),
                                    bootstrapAdminId));
            assertThat(duplicateIdentity.getHttpStatus())
                    .isEqualTo(org.springframework.http.HttpStatus.CONFLICT);
            assertThat(jdbcTemplate.queryForObject(
                            "SELECT count(*) FROM javara_users WHERE email = ?",
                            Integer.class,
                            duplicateIdentityEmail))
                    .isZero();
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
        platformPermissionCreatedByTest = jdbcTemplate.update(
                """
                INSERT INTO javara_permissions (permission_key, description)
                VALUES ('platform:roles:manage', 'Platform-only role administration')
                ON CONFLICT (permission_key) DO NOTHING
                """) == 1;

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

        TenantContextHolder.set(
                new TenantContextHolder.TenantContext(tenant.id(), tenant.key()));
        try {
            assertThat(userRoleService.rolesForUser(tenantAdminId))
                    .contains(legacyRoleKey);
            assertThat(userRoleService.authoritiesForUser(tenantAdminId))
                    .extracting(authority -> authority.getAuthority())
                    .doesNotContain("platform:roles:manage");
        } finally {
            TenantContextHolder.clear();
        }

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
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM javara_user_roles WHERE role_key = ?",
                        Integer.class,
                        "FORGED_PLATFORM_ROLE"))
                .isZero();

        String guardedRoleKey = "PLATFORM_PERMISSION_GUARD_"
                + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
        roleKeysToCleanUp.add(guardedRoleKey);
        mockMvc.perform(post("/api/v1/roles")
                        .header("Authorization", "Bearer platform-admin-token")
                        .header(TenantContextFilter.TENANT_HEADER, tenant.key())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "key": "%s",
                                  "displayName": "Platform permission guard",
                                  "description": "Must remain unchanged after rejected update",
                                  "permissions": ["auth:self"]
                                }
                                """.formatted(guardedRoleKey)))
                .andExpect(status().isCreated());

        mockMvc.perform(put("/api/v1/roles/{roleKey}", guardedRoleKey)
                        .header("Authorization", "Bearer platform-admin-token")
                        .header(TenantContextFilter.TENANT_HEADER, tenant.key())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "key": "%s",
                                  "displayName": "Platform permission guard",
                                  "description": "Must remain unchanged after rejected update",
                                  "permissions": ["platform:roles:manage"]
                                }
                                """.formatted(guardedRoleKey)))
                .andExpect(status().isBadRequest());
        assertThat(jdbcTemplate.queryForList(
                        """
                        SELECT permission_key
                        FROM javara_user_role_details
                        WHERE role_id = (
                            SELECT id FROM javara_user_roles WHERE role_key = ?
                        )
                        """,
                        String.class,
                        guardedRoleKey))
                .containsExactly("auth:self");
        assertThat(jdbcTemplate.queryForObject(
                        """
                        SELECT COUNT(*)
                        FROM javara_platform_role_audit_events
                        WHERE role_key = ? AND event_type = 'ROLE_UPDATED'
                        """,
                        Integer.class,
                        guardedRoleKey))
                .isZero();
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
    void createsExternalInvitationsAndValidatesRolesEmailAndDelivery() {
        TestTenant tenant = createTenant("external-invitation-create");
        UUID bootstrapAdminId = jdbcTemplate.queryForObject(
                "SELECT id FROM javara_users WHERE email = ?",
                UUID.class,
                "external-admin@example.com");
        userRoleService.assignInitialRoles(
                bootstrapAdminId, tenant.id(), List.of("TENANT_ADMIN"), bootstrapAdminId);
        String email = "invite-create-" + UUID.randomUUID() + "@example.com";
        when(emailNotificationService.isEnabled()).thenReturn(true);

        TenantContextHolder.set(
                new TenantContextHolder.TenantContext(tenant.id(), tenant.key()));
        try {
            var invitation = externalIdpInvitationService.create(
                    new ExternalIdpInvitationRequest(
                            email,
                            "https://invitation.example/tenant",
                            "USER",
                            null),
                    bootstrapAdminId);
            assertThat(invitation.email()).isEqualTo(email);
            assertThat(invitation.roleKey()).isEqualTo("USER");
            assertThat(jdbcTemplate.queryForObject(
                            "SELECT identity_recovery FROM javara_tenant_invitations WHERE id = ?",
                            Boolean.class,
                            invitation.id()))
                    .isFalse();
            verify(emailNotificationService).externalIdentityInvitation(
                    eq(email),
                    anyString(),
                    eq("USER"),
                    anyString(),
                    eq(Duration.ofHours(24)));

            ApiException invalidRole = org.junit.jupiter.api.Assertions.assertThrows(
                    ApiException.class,
                    () -> externalIdpInvitationService.create(
                            new ExternalIdpInvitationRequest(
                                    "invalid-role@example.com",
                                    "https://invitation.example/tenant",
                                    "UNKNOWN_ROLE",
                                    null),
                            bootstrapAdminId));
            assertThat(invalidRole.getHttpStatus())
                    .isEqualTo(org.springframework.http.HttpStatus.BAD_REQUEST);

            ApiException invalidEmail = org.junit.jupiter.api.Assertions.assertThrows(
                    ApiException.class,
                    () -> externalIdpInvitationService.create(
                            new ExternalIdpInvitationRequest(
                                    "not-an-email",
                                    "https://invitation.example/tenant",
                                    "USER",
                                    null),
                            bootstrapAdminId));
            assertThat(invalidEmail.getHttpStatus())
                    .isEqualTo(org.springframework.http.HttpStatus.BAD_REQUEST);

            ApiException privilegedRole = org.junit.jupiter.api.Assertions.assertThrows(
                    ApiException.class,
                    () -> externalIdpInvitationService.create(
                            new ExternalIdpInvitationRequest(
                                    "privileged-role@example.com",
                                    "https://invitation.example/tenant",
                                    "TENANT_ADMIN",
                                    null),
                            UUID.randomUUID()));
            assertThat(privilegedRole.getHttpStatus())
                    .isEqualTo(org.springframework.http.HttpStatus.FORBIDDEN);

            ApiException untrustedIssuer = org.junit.jupiter.api.Assertions.assertThrows(
                    ApiException.class,
                    () -> externalIdpInvitationService.create(
                            new ExternalIdpInvitationRequest(
                                    "untrusted-issuer@example.com",
                                    "https://untrusted.example/tenant",
                                    "USER",
                                    null),
                            bootstrapAdminId));
            assertThat(untrustedIssuer.getHttpStatus())
                    .isEqualTo(org.springframework.http.HttpStatus.FORBIDDEN);

            when(emailNotificationService.isEnabled()).thenReturn(false);
            ApiException deliveryDisabled = org.junit.jupiter.api.Assertions.assertThrows(
                    ApiException.class,
                    () -> externalIdpInvitationService.create(
                            new ExternalIdpInvitationRequest(
                                    "delivery-disabled@example.com",
                                    "https://invitation.example/tenant",
                                    "USER",
                                    null),
                            bootstrapAdminId));
            assertThat(deliveryDisabled.getHttpStatus())
                    .isEqualTo(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE);
        } finally {
            TenantContextHolder.clear();
        }
    }

    @Test
    void externalTenantProvisioningCreatesInitialAdministratorInvitation() {
        when(emailNotificationService.isEnabled()).thenReturn(true);
        String tenantKey = "external-setup-" + UUID.randomUUID().toString().substring(0, 8);
        String adminEmail = "external-tenant-admin-" + UUID.randomUUID() + "@example.com";

        UUID tenantId = externalIdpInvitationService.provisionTenant(
                tenantKey,
                "External IdP setup test",
                TenantIdentityModel.GLOBAL,
                TenantRegistrationPolicy.ADMIN_INVITE,
                adminEmail,
                "https://invitation.example/tenant");
        tenantIdsToCleanUp.add(tenantId);

        assertThat(jdbcTemplate.queryForObject(
                        """
                        SELECT count(*)
                        FROM javara_tenant_invitations
                        WHERE tenant_id = ?
                          AND email = ?
                          AND role_key = 'TENANT_ADMIN'
                          AND external_issuer_uri = ?
                          AND target_user_id IS NULL
                          AND identity_recovery = FALSE
                        """,
                        Integer.class,
                        tenantId,
                        adminEmail,
                        "https://invitation.example/tenant"))
                .isEqualTo(1);
        verify(emailNotificationService).externalIdentityInvitation(
                eq(adminEmail),
                eq("External IdP setup test"),
                eq("TENANT_ADMIN"),
                anyString(),
                eq(Duration.ofHours(24)));
    }

    @Test
    void acceptsInvitationForAnExplicitExistingLocalAccount() {
        TestTenant tenant = createTenant("existing-account-invitation");
        UUID bootstrapAdminId = jdbcTemplate.queryForObject(
                "SELECT id FROM javara_users WHERE email = ?",
                UUID.class,
                "external-admin@example.com");
        String email = "existing-invitee-" + UUID.randomUUID() + "@example.com";
        UserEntity existingUser = new UserEntity();
        existingUser.setId(UUID.randomUUID());
        existingUser.setEmail(email);
        existingUser.setAuthenticationSource(AuthenticationSource.LOCAL);
        existingUser.setPassword("existing-local-password-hash");
        existingUser.setIsActive(true);
        existingUser.setEmailVerified(true);
        userRepository.saveAndFlush(existingUser);
        userIdsToCleanUp.add(existingUser.getId());
        when(emailNotificationService.isEnabled()).thenReturn(true);

        TenantContextHolder.set(
                new TenantContextHolder.TenantContext(tenant.id(), tenant.key()));
        try {
            ApiException implicitLink = org.junit.jupiter.api.Assertions.assertThrows(
                    ApiException.class,
                    () -> externalIdpInvitationService.create(
                            new ExternalIdpInvitationRequest(
                                    email,
                                    "https://invitation.example/tenant",
                                    "USER",
                                    null),
                            bootstrapAdminId));
            assertThat(implicitLink.getHttpStatus())
                    .isEqualTo(org.springframework.http.HttpStatus.CONFLICT);

            externalIdpInvitationService.create(
                    new ExternalIdpInvitationRequest(
                            email,
                            "https://invitation.example/tenant",
                            "USER",
                            existingUser.getId()),
                    bootstrapAdminId);
        } finally {
            TenantContextHolder.clear();
        }
        org.mockito.ArgumentCaptor<String> invitationToken =
                org.mockito.ArgumentCaptor.forClass(String.class);
        verify(emailNotificationService).externalIdentityInvitation(
                eq(email),
                anyString(),
                eq("USER"),
                invitationToken.capture(),
                eq(Duration.ofHours(24)));

        var accepted = externalIdpInvitationService.accept(
                invitationToken.getValue(),
                jwt("https://invitation.example/tenant", email, true));

        assertThat(accepted.userId()).isEqualTo(existingUser.getId());
        assertThat(readUser(existingUser.getId()).getAuthenticationSource())
                .isEqualTo(AuthenticationSource.EXTERNAL);
        assertThat(readUser(existingUser.getId()).getPassword()).isNull();
        assertThat(activeMembershipCount(existingUser.getId(), tenant.id())).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject(
                        """
                        SELECT count(*)
                        FROM javara_user_role_assignments assignment
                        JOIN javara_user_roles role ON role.id = assignment.role_id
                        WHERE assignment.user_id = ?
                          AND assignment.tenant_id = ?
                          AND role.role_key = 'USER'
                        """,
                        Integer.class,
                        existingUser.getId(),
                        tenant.id()))
                .isEqualTo(1);

        TenantContextHolder.set(
                new TenantContextHolder.TenantContext(tenant.id(), tenant.key()));
        try {
            ApiException activeMember = org.junit.jupiter.api.Assertions.assertThrows(
                    ApiException.class,
                    () -> externalIdpInvitationService.create(
                            new ExternalIdpInvitationRequest(
                                    email,
                                    "https://invitation.example/tenant",
                                    "USER",
                                    existingUser.getId()),
                            bootstrapAdminId));
            assertThat(activeMember.getHttpStatus())
                    .isEqualTo(org.springframework.http.HttpStatus.CONFLICT);
        } finally {
            TenantContextHolder.clear();
        }
    }

    @Test
    void rejectsExpiredRevokedAndInactiveTenantInvitations() {
        TestTenant activeTenant = createTenant("invitation-state");
        String expiredToken = "expired-invitation-" + UUID.randomUUID();
        String expiredEmail = "expired-" + UUID.randomUUID() + "@example.com";
        insertInvitation(
                activeTenant.id(),
                expiredEmail,
                expiredToken,
                "https://invitation.example/tenant",
                Instant.now().minusSeconds(1));
        assertThat(org.junit.jupiter.api.Assertions.assertThrows(
                        ApiException.class,
                        () -> externalIdpInvitationService.accept(
                                expiredToken,
                                jwt("https://invitation.example/tenant", expiredEmail, true)))
                .getHttpStatus()).isEqualTo(org.springframework.http.HttpStatus.BAD_REQUEST);

        String revokedToken = "revoked-invitation-" + UUID.randomUUID();
        String revokedEmail = "revoked-" + UUID.randomUUID() + "@example.com";
        insertInvitation(
                activeTenant.id(),
                revokedEmail,
                revokedToken,
                "https://invitation.example/tenant",
                Instant.now().plusSeconds(600));
        jdbcTemplate.update(
                "UPDATE javara_tenant_invitations SET revoked_at = CURRENT_TIMESTAMP "
                        + "WHERE token_hash = ?",
                hashToken(revokedToken));
        assertThat(org.junit.jupiter.api.Assertions.assertThrows(
                        ApiException.class,
                        () -> externalIdpInvitationService.accept(
                                revokedToken,
                                jwt("https://invitation.example/tenant", revokedEmail, true)))
                .getHttpStatus()).isEqualTo(org.springframework.http.HttpStatus.BAD_REQUEST);

        TestTenant suspendedTenant = createTenant("suspended-invitation");
        String suspendedToken = "suspended-invitation-" + UUID.randomUUID();
        String suspendedEmail = "suspended-" + UUID.randomUUID() + "@example.com";
        insertInvitation(
                suspendedTenant.id(),
                suspendedEmail,
                suspendedToken,
                "https://invitation.example/tenant",
                Instant.now().plusSeconds(600));
        jdbcTemplate.update(
                "UPDATE javara_tenants SET status = 'SUSPENDED' WHERE id = ?",
                suspendedTenant.id());
        assertThat(org.junit.jupiter.api.Assertions.assertThrows(
                        ApiException.class,
                        () -> externalIdpInvitationService.accept(
                                suspendedToken,
                                jwt("https://invitation.example/tenant", suspendedEmail, true)))
                .getHttpStatus()).isEqualTo(org.springframework.http.HttpStatus.BAD_REQUEST);
    }

    @Test
    void emailDeliveryRunsAfterCommitAndFailureDoesNotRollbackInvitation() {
        String email = "smtp-failure-" + UUID.randomUUID() + "@example.com";
        String rawToken = "smtp-failure-token-" + UUID.randomUUID();
        doThrow(new MailSendException("SMTP unavailable"))
                .when(emailDelivery)
                .send(eq(email), eq("External IdP invitation"), anyString());

        TestTenant tenant = new TransactionTemplate(transactionManager).execute(status -> {
            TestTenant created = createTenant("smtp-after-commit");
            insertInvitation(
                    created.id(),
                    email,
                    rawToken,
                    "https://invitation.example/tenant",
                    Instant.now().plusSeconds(600));
            eventPublisher.publishEvent(new EmailMessageEvent(
                    EmailEventType.TENANT_INVITATION,
                    email,
                    "External IdP invitation",
                    "Single-use invitation"));
            verifyNoInteractions(emailDelivery);
            return created;
        });

        assertThat(tenant).isNotNull();
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT count(*) FROM javara_tenant_invitations WHERE token_hash = ?",
                        Integer.class,
                        hashToken(rawToken)))
                .isEqualTo(1);
        verify(emailDelivery)
                .send(eq(email), eq("External IdP invitation"), eq("Single-use invitation"));
    }

    @Test
    void revocationAndRecoveryPreserveAccountWithoutRestoringLocalPassword() throws Exception {
        TestTenant tenant = createTenant(
                "identity-recovery", TenantIdentityModel.TENANT_LOCAL);
        String actorSubject = "recovery-admin-" + UUID.randomUUID();
        String targetEmail = "recovery-target-" + UUID.randomUUID() + "@example.com";
        String firstSubject = "recovery-first-" + UUID.randomUUID();
        String secondSubject = "recovery-second-" + UUID.randomUUID();
        String legacyPasswordHash = "old-local-password-hash";
        UUID actorUserId = UUID.randomUUID();
        UUID targetUserId = UUID.randomUUID();
        new TransactionTemplate(transactionManager).executeWithoutResult(transactionStatus -> {
            UserEntity actor = new UserEntity();
            actor.setId(actorUserId);
            actor.setEmail(actorSubject + "@example.com");
            actor.setIdentityTenantId(tenant.id());
            actor.setAuthenticationSource(AuthenticationSource.EXTERNAL);
            actor.setPassword(null);
            actor.setIsActive(true);
            actor.setEmailVerified(true);
            userRepository.saveAndFlush(actor);

            UserEntity target = new UserEntity();
            target.setId(targetUserId);
            target.setEmail(targetEmail);
            target.setIdentityTenantId(tenant.id());
            target.setAuthenticationSource(AuthenticationSource.LOCAL);
            target.setPassword(legacyPasswordHash);
            target.setIsActive(true);
            target.setEmailVerified(true);
            userRepository.saveAndFlush(target);

            userRoleService.assignInitialRoles(
                    actorUserId, tenant.id(), List.of("TENANT_ADMIN"), actorUserId);
            userRoleService.assignInitialRoles(
                    targetUserId, tenant.id(), List.of("TENANT_ADMIN"), actorUserId);

            TenantContextHolder.set(
                    new TenantContextHolder.TenantContext(tenant.id(), tenant.key()));
            try {
                externalIdentityService.link(
                        actorUserId,
                        "https://issuer.example/tenant",
                        actorSubject,
                        actorUserId);
                externalIdentityService.link(
                        targetUserId,
                        "https://issuer.example/tenant",
                        firstSubject,
                        actorUserId);
                externalIdentityService.link(
                        targetUserId,
                        "https://issuer.example/tenant",
                        secondSubject,
                        actorUserId);
            } finally {
                TenantContextHolder.clear();
            }
        });
        userIdsToCleanUp.add(actorUserId);
        userIdsToCleanUp.add(targetUserId);

        String firstToken = "recovery-first-token";
        String secondToken = "recovery-second-token";
        String actorToken = "recovery-admin-token";
        when(externalIdpJwtDecoder.decode(firstToken))
                .thenReturn(externalJwt(firstSubject, firstToken));
        when(externalIdpJwtDecoder.decode(secondToken))
                .thenReturn(externalJwt(secondSubject, secondToken));
        when(externalIdpJwtDecoder.decode(actorToken))
                .thenReturn(externalJwt(actorSubject, actorToken));

        mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", "Bearer " + firstToken)
                        .header(TenantContextFilter.TENANT_HEADER, tenant.key()))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", "Bearer " + secondToken)
                        .header(TenantContextFilter.TENANT_HEADER, tenant.key()))
                .andExpect(status().isOk());
        assertThat(readUser(targetUserId).getAuthenticationSource())
                .isEqualTo(AuthenticationSource.EXTERNAL);
        assertThat(readUser(targetUserId).getPassword()).isNull();

        UUID firstIdentityId = activeIdentityId(targetUserId, firstSubject);
        UUID secondIdentityId = activeIdentityId(targetUserId, secondSubject);
        TenantContextHolder.set(
                new TenantContextHolder.TenantContext(tenant.id(), tenant.key()));
        try {
            externalIdentityService.revoke(firstIdentityId, actorUserId);
        } finally {
            TenantContextHolder.clear();
        }
        mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", "Bearer " + firstToken)
                        .header(TenantContextFilter.TENANT_HEADER, tenant.key()))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", "Bearer " + secondToken)
                        .header(TenantContextFilter.TENANT_HEADER, tenant.key()))
                .andExpect(status().isOk());

        TenantContextHolder.set(
                new TenantContextHolder.TenantContext(tenant.id(), tenant.key()));
        try {
            externalIdentityService.revoke(secondIdentityId, actorUserId);
        } finally {
            TenantContextHolder.clear();
        }
        mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", "Bearer " + secondToken)
                        .header(TenantContextFilter.TENANT_HEADER, tenant.key()))
                .andExpect(status().isUnauthorized());
        assertThat(readUser(targetUserId).getIsActive()).isTrue();
        assertThat(readUser(targetUserId).getAuthenticationSource())
                .isEqualTo(AuthenticationSource.EXTERNAL);
        assertThat(readUser(targetUserId).getPassword()).isNull();
        assertThat(activeIdentityCount(targetUserId)).isZero();
        assertThat(activeMembershipCount(targetUserId, tenant.id())).isEqualTo(1);
        int roleAssignmentCountBeforeRecovery =
                roleAssignmentCount(targetUserId, tenant.id());

        when(emailNotificationService.isEnabled()).thenReturn(true);
        var recoveryResponse = mockMvc.perform(post("/api/v1/external/invitations/recovery")
                        .header("Authorization", "Bearer " + actorToken)
                        .header(TenantContextFilter.TENANT_HEADER, tenant.key())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"userId":"%s","issuerUri":"https://invitation.example/tenant"}
                                """.formatted(targetUserId)))
                .andExpect(status().isOk())
                .andReturn();

        org.mockito.ArgumentCaptor<String> invitationToken =
                org.mockito.ArgumentCaptor.forClass(String.class);
        verify(emailNotificationService).externalIdentityRecoveryInvitation(
                eq(targetEmail),
                anyString(),
                invitationToken.capture(),
                eq(Duration.ofHours(24)));
        assertThat(recoveryResponse.getResponse().getContentAsString())
                .doesNotContain(invitationToken.getValue());

        String recoveredToken = "recovered-external-token";
        when(externalIdpJwtDecoder.decode(recoveredToken))
                .thenReturn(jwt(
                        "https://invitation.example/tenant",
                        targetEmail,
                        true));
        mockMvc.perform(post("/api/v1/external/invitations/accept")
                        .header("Authorization", "Bearer " + recoveredToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + invitationToken.getValue() + "\"}"))
                .andExpect(status().isOk());

        assertThat(readUser(targetUserId).getIsActive()).isTrue();
        assertThat(readUser(targetUserId).getAuthenticationSource())
                .isEqualTo(AuthenticationSource.EXTERNAL);
        assertThat(readUser(targetUserId).getPassword()).isNull();
        assertThat(activeIdentityCount(targetUserId)).isEqualTo(1);
        assertThat(activeMembershipCount(targetUserId, tenant.id())).isEqualTo(1);
        assertThat(roleAssignmentCount(targetUserId, tenant.id()))
                .isEqualTo(roleAssignmentCountBeforeRecovery);
        mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", "Bearer " + recoveredToken)
                        .header(TenantContextFilter.TENANT_HEADER, tenant.key()))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", "Bearer " + secondToken)
                        .header(TenantContextFilter.TENANT_HEADER, tenant.key()))
                .andExpect(status().isUnauthorized());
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

    private TestTenant createTenant(String prefix, TenantIdentityModel identityModel) {
        String tenantKey = prefix + "-" + UUID.randomUUID().toString().substring(0, 8);
        UUID tenantId = jdbcTemplate.queryForObject(
                """
                INSERT INTO javara_tenants (tenant_key, display_name, identity_model)
                VALUES (?, ?, ?)
                RETURNING id
                """,
                UUID.class,
                tenantKey,
                prefix,
                identityModel.name());
        tenantIdsToCleanUp.add(tenantId);
        return new TestTenant(tenantId, tenantKey);
    }

    private UserEntity readUser(UUID userId) {
        return userRepository.findById(userId).orElseThrow();
    }

    private UUID activeIdentityId(UUID userId, String subject) {
        return jdbcTemplate.queryForObject(
                """
                SELECT id
                FROM javara_external_identities
                WHERE user_id = ? AND issuer_uri = ? AND subject = ? AND revoked_at IS NULL
                """,
                UUID.class,
                userId,
                "https://issuer.example/tenant",
                subject);
    }

    private int activeIdentityCount(UUID userId) {
        return jdbcTemplate.queryForObject(
                """
                SELECT count(*)
                FROM javara_external_identities
                WHERE user_id = ? AND revoked_at IS NULL
                """,
                Integer.class,
                userId);
    }

    private int activeMembershipCount(UUID userId, UUID tenantId) {
        return jdbcTemplate.queryForObject(
                """
                SELECT count(*)
                FROM javara_tenant_memberships
                WHERE user_id = ? AND tenant_id = ? AND status = 'ACTIVE'
                """,
                Integer.class,
                userId,
                tenantId);
    }

    private int roleAssignmentCount(UUID userId, UUID tenantId) {
        return jdbcTemplate.queryForObject(
                """
                SELECT count(*)
                FROM javara_user_role_assignments
                WHERE user_id = ? AND tenant_id = ?
                """,
                Integer.class,
                userId,
                tenantId);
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
