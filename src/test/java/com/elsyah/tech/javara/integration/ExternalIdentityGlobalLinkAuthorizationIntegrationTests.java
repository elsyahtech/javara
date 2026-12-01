package com.elsyah.tech.javara.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;

import com.elsyah.tech.javara.entity.user.AuthenticationSource;
import com.elsyah.tech.javara.entity.user.UserEntity;
import com.elsyah.tech.javara.exception.ApiException;
import com.elsyah.tech.javara.middleware.tenancy.TenantContextHolder;
import com.elsyah.tech.javara.repository.user.UserRepository;
import com.elsyah.tech.javara.service.user.ExternalIdentityService;
import com.elsyah.tech.javara.service.user.UserRoleService;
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
    "app.security.jwt.signing-key=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
    "app.security.jwt.transport=BEARER",
    "app.security.bootstrap-admin.enabled=false",
    "app.tenancy.mode=SHARED",
    "spring.flyway.schemas=javara_global_link_test",
    "spring.flyway.default-schema=javara_global_link_test",
    "spring.datasource.hikari.connection-init-sql=CREATE SCHEMA IF NOT EXISTS javara_global_link_test; SET search_path TO javara_global_link_test"
})
class ExternalIdentityGlobalLinkAuthorizationIntegrationTests
        extends PostgresRedisTestSupport {
    private static final String ISSUER = "https://issuer.example/tenant";
    private static final String PRESERVED_PASSWORD_HASH = "existing-password-hash";

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserRoleService userRoleService;

    @Autowired
    private ExternalIdentityService externalIdentityService;

    private final List<UUID> tenantIdsToCleanUp = new ArrayList<>();
    private final List<UUID> userIdsToCleanUp = new ArrayList<>();

    @AfterEach
    void cleanUpFixtures() {
        TenantContextHolder.clear();
        tenantIdsToCleanUp.forEach(tenantId -> {
            jdbcTemplate.update(
                    "DELETE FROM javara_role_audit_events WHERE tenant_id = ?", tenantId);
            jdbcTemplate.update(
                    "DELETE FROM javara_tenant_membership_audit_events WHERE tenant_id = ?",
                    tenantId);
        });
        userIdsToCleanUp.forEach(userId ->
                jdbcTemplate.update("DELETE FROM javara_users WHERE id = ?", userId));
        tenantIdsToCleanUp.forEach(tenantId ->
                jdbcTemplate.update("DELETE FROM javara_tenants WHERE id = ?", tenantId));
        userIdsToCleanUp.clear();
        tenantIdsToCleanUp.clear();
    }

    @Test
    void tenantAdministratorCannotLinkGlobalAccountAcrossSharedTenants() {
        TenantFixture fixture = createFixture();
        assertThat(userRepository.hasPermission(
                        fixture.tenantAdministratorId(), "users:manage", fixture.tenantAId()))
                .isTrue();

        TenantContextHolder.set(new TenantContextHolder.TenantContext(
                fixture.tenantAId(), fixture.tenantAKey()));
        ApiException exception = assertThrows(
                ApiException.class,
                () -> externalIdentityService.link(
                        fixture.globalUserId(),
                        ISSUER,
                        "global-user-subject",
                        fixture.tenantAdministratorId()));

        assertThat(exception.getHttpStatus()).isEqualTo(HttpStatus.FORBIDDEN);
        assertGlobalUserUnchanged(fixture.globalUserId());
        assertThat(countActiveLink("global-user-subject")).isZero();
    }

    @Test
    void platformAdministratorCanLinkGlobalAccountInSharedMode() {
        TenantFixture fixture = createFixture();
        UUID platformAdministratorId = createUser("platform-admin");
        userRoleService.assignInitialRoles(
                platformAdministratorId, fixture.tenantAId(), List.of("TENANT_ADMIN"));
        jdbcTemplate.update(
                "INSERT INTO javara_platform_administrators (user_id) VALUES (?)",
                platformAdministratorId);

        TenantContextHolder.set(new TenantContextHolder.TenantContext(
                fixture.tenantAId(), fixture.tenantAKey()));
        externalIdentityService.link(
                fixture.globalUserId(),
                ISSUER,
                "platform-admin-linked-subject",
                platformAdministratorId);

        UserEntity linkedUser = userRepository.findById(fixture.globalUserId()).orElseThrow();
        assertThat(linkedUser.getAuthenticationSource()).isEqualTo(AuthenticationSource.EXTERNAL);
        assertThat(linkedUser.getPassword()).isNull();
        assertThat(linkedUser.isPasswordResetRequired()).isFalse();
        assertThat(linkedUser.isPasswordResetSupportRequired()).isFalse();
        assertThat(countActiveLink("platform-admin-linked-subject")).isEqualTo(1);
    }

    @Test
    void tenantAdministratorCannotRevokeGlobalIdentityInSharedMode() {
        TenantFixture fixture = createFixture();
        UUID platformAdministratorId = createUser("platform-revoker");
        userRoleService.assignInitialRoles(
                platformAdministratorId, fixture.tenantAId(), List.of("TENANT_ADMIN"));
        jdbcTemplate.update(
                "INSERT INTO javara_platform_administrators (user_id) VALUES (?)",
                platformAdministratorId);

        TenantContextHolder.set(new TenantContextHolder.TenantContext(
                fixture.tenantAId(), fixture.tenantAKey()));
        externalIdentityService.link(
                fixture.globalUserId(),
                ISSUER,
                "global-revoke-subject",
                platformAdministratorId);
        UUID identityId = jdbcTemplate.queryForObject(
                """
                SELECT id
                FROM javara_external_identities
                WHERE issuer_uri = ? AND subject = ? AND revoked_at IS NULL
                """,
                UUID.class,
                ISSUER,
                "global-revoke-subject");

        ApiException exception = assertThrows(
                ApiException.class,
                () -> externalIdentityService.revoke(
                        identityId, fixture.tenantAdministratorId()));
        assertThat(exception.getHttpStatus()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(countActiveLink("global-revoke-subject")).isEqualTo(1);

        externalIdentityService.revoke(identityId, platformAdministratorId);
        assertThat(countActiveLink("global-revoke-subject")).isZero();
    }

    @Test
    void listingGlobalIdentitiesRequiresMembershipAndIncludesRevokedLinksAcrossTenants() {
        TenantFixture fixture = createFixture();
        UUID platformAdministratorId = createUser("platform-list-admin");
        userRoleService.assignInitialRoles(
                platformAdministratorId, fixture.tenantAId(), List.of("TENANT_ADMIN"));
        jdbcTemplate.update(
                "INSERT INTO javara_platform_administrators (user_id) VALUES (?)",
                platformAdministratorId);

        TenantContextHolder.set(new TenantContextHolder.TenantContext(
                fixture.tenantAId(), fixture.tenantAKey()));
        UUID identityId;
        try {
            externalIdentityService.link(
                    fixture.globalUserId(),
                    ISSUER,
                    "global-list-subject",
                    platformAdministratorId);
            var links = externalIdentityService.listForUser(fixture.globalUserId());
            assertThat(links).hasSize(1);
            identityId = links.getFirst().id();

            externalIdentityService.revoke(identityId, platformAdministratorId);
            assertThat(externalIdentityService.listForUser(fixture.globalUserId()))
                    .singleElement()
                    .satisfies(link -> assertThat(link.revokedAt()).isNotNull());
        } finally {
            TenantContextHolder.clear();
        }

        TenantContextHolder.set(new TenantContextHolder.TenantContext(
                fixture.tenantBId(), fixture.tenantBKey()));
        try {
            assertThat(externalIdentityService.listForUser(fixture.globalUserId()))
                    .singleElement()
                    .satisfies(link -> assertThat(link.id()).isEqualTo(identityId));
        } finally {
            TenantContextHolder.clear();
        }

        TestTenant unrelatedTenant = createTenant("unrelated-identity-list");
        TenantContextHolder.set(new TenantContextHolder.TenantContext(
                unrelatedTenant.id(), unrelatedTenant.key()));
        try {
            ApiException exception = assertThrows(
                    ApiException.class,
                    () -> externalIdentityService.listForUser(fixture.globalUserId()));
            assertThat(exception.getHttpStatus()).isEqualTo(HttpStatus.NOT_FOUND);
        } finally {
            TenantContextHolder.clear();
        }
    }

    private TenantFixture createFixture() {
        TestTenant tenantA = createTenant("tenant-a");
        TestTenant tenantB = createTenant("tenant-b");
        UUID tenantAdministratorId = createUser("tenant-admin");
        UUID globalUserId = createUser("global-user");

        userRoleService.assignInitialRoles(
                tenantAdministratorId, tenantA.id(), List.of("TENANT_ADMIN"));
        userRoleService.assignInitialRoles(globalUserId, tenantA.id(), List.of("USER"));
        userRoleService.assignInitialRoles(globalUserId, tenantB.id(), List.of("USER"));
        return new TenantFixture(
                tenantA.id(),
                tenantA.key(),
                tenantB.id(),
                tenantB.key(),
                tenantAdministratorId,
                globalUserId);
    }

    private TestTenant createTenant(String prefix) {
        String key = tenantKey(UUID.randomUUID(), prefix);
        UUID tenantId = jdbcTemplate.queryForObject(
                """
                INSERT INTO javara_tenants (tenant_key, display_name, identity_model)
                VALUES (?, ?, 'GLOBAL')
                RETURNING id
                """,
                UUID.class,
                key,
                prefix);
        tenantIdsToCleanUp.add(tenantId);
        return new TestTenant(tenantId, key);
    }

    private static String tenantKey(UUID id, String prefix) {
        return prefix + "-" + id.toString().substring(0, 8);
    }

    private UUID createUser(String prefix) {
        UserEntity user = new UserEntity();
        user.setId(UUID.randomUUID());
        user.setEmail(prefix + "-" + user.getId() + "@example.com");
        user.setPassword(PRESERVED_PASSWORD_HASH);
        user.setIsActive(true);
        user.setPasswordResetRequired(true);
        user.setPasswordResetSupportRequired(true);
        UserEntity createdUser = userRepository.saveAndFlush(user);
        userIdsToCleanUp.add(createdUser.getId());
        return createdUser.getId();
    }

    private void assertGlobalUserUnchanged(UUID userId) {
        UserEntity user = userRepository.findById(userId).orElseThrow();
        assertThat(user.getIdentityTenantId()).isNull();
        assertThat(user.getAuthenticationSource()).isEqualTo(AuthenticationSource.LOCAL);
        assertThat(user.getPassword()).isEqualTo(PRESERVED_PASSWORD_HASH);
        assertThat(user.isPasswordResetRequired()).isTrue();
        assertThat(user.isPasswordResetSupportRequired()).isTrue();
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT count(*) FROM javara_tenant_memberships WHERE user_id = ?",
                        Integer.class,
                        userId))
                .isEqualTo(2);
    }

    private int countActiveLink(String subject) {
        return jdbcTemplate.queryForObject(
                """
                SELECT count(*)
                FROM javara_external_identities
                WHERE issuer_uri = ? AND subject = ? AND revoked_at IS NULL
                """,
                Integer.class,
                ISSUER,
                subject);
    }

    private record TenantFixture(
            UUID tenantAId,
            String tenantAKey,
            UUID tenantBId,
            String tenantBKey,
            UUID tenantAdministratorId,
            UUID globalUserId) {}

    private record TestTenant(UUID id, String key) {}
}
