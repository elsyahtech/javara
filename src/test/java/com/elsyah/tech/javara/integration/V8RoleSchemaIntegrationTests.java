package com.elsyah.tech.javara.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;
import javax.sql.DataSource;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationVersion;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.FileSystemResource;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.security.web.webauthn.api.Bytes;
import org.springframework.security.web.webauthn.api.ImmutablePublicKeyCredentialUserEntity;
import org.springframework.security.web.webauthn.management.PublicKeyCredentialUserEntityRepository;

import com.elsyah.tech.javara.middleware.tenancy.TenantIdentityModel;
import com.elsyah.tech.javara.middleware.tenancy.TenantRegistrationPolicy;
import com.elsyah.tech.javara.middleware.tenancy.TenantScopeService;
import com.elsyah.tech.javara.repository.user.UserRepository;
import com.elsyah.tech.javara.service.email.EmailNotificationService;
import com.elsyah.tech.javara.service.tenancy.TenantInvitationService;
import com.elsyah.tech.javara.service.user.PasswordPolicyService;
import com.elsyah.tech.javara.service.user.UserRoleService;
import com.elsyah.tech.javara.testsupport.PostgresRedisTestSupport;
import com.elsyah.tech.javara.utils.security.PasswordHashService;

@SpringBootTest(properties = {
        "app.security.jwt.signing-key=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "app.security.bootstrap-admin.enabled=false"
})
class V8RoleSchemaIntegrationTests extends PostgresRedisTestSupport {
    @Autowired
    private DataSource dataSource;

    @Autowired
    private PublicKeyCredentialUserEntityRepository webAuthnUserRepository;

    @Test
    void webAuthnJdbcRepositoryUsesPrefixedTable() {
        Bytes userId = new Bytes(UUID.randomUUID().toString().getBytes(StandardCharsets.UTF_8));
        String username = "webauthn-" + UUID.randomUUID();
        var user = ImmutablePublicKeyCredentialUserEntity.builder()
                .id(userId)
                .name(username)
                .displayName("WebAuthn test")
                .build();

        try {
            webAuthnUserRepository.save(user);

            var storedUser = webAuthnUserRepository.findById(userId);
            assertEquals(username, storedUser.getName());
        } finally {
            webAuthnUserRepository.delete(userId);
        }
    }

    @Test
    void v8CreatesPrefixedRoleFoundationWithoutLegacyRoleColumn() {
        String schema = "migration_test_" + UUID.randomUUID().toString().replace("-", "");
        String qualifiedSchema = "\"" + schema + "\"";
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);

        try {
            migrate(schema, "8");

            assertEquals(
                    2,
                    jdbc.queryForObject(
                            "SELECT COUNT(*) FROM " + qualifiedSchema
                                    + ".javara_user_roles WHERE role_key IN ('USER', 'ADMIN')",
                            Integer.class));
            assertEquals(
                    2,
                    jdbc.queryForObject(
                            """
                            SELECT COUNT(*)
                            FROM information_schema.columns
                            WHERE table_schema = ?
                              AND column_name = 'authorization_revision'
                              AND table_name IN ('javara_tenants', 'javara_tenant_memberships')
                              AND is_nullable = 'NO'
                              AND column_default = '0'
                            """,
                            Integer.class,
                            schema));
            assertEquals(
                    2,
                    jdbc.queryForObject(
                            """
                            SELECT COUNT(*)
                            FROM pg_constraint constraint_definition
                            JOIN pg_class table_definition
                              ON table_definition.oid = constraint_definition.conrelid
                            JOIN pg_namespace schema_definition
                              ON schema_definition.oid = table_definition.relnamespace
                            WHERE schema_definition.nspname = ?
                              AND constraint_definition.contype = 'c'
                              AND pg_get_constraintdef(constraint_definition.oid)
                                  LIKE '%authorization_revision >= 0%'
                            """,
                            Integer.class,
                            schema));
            assertEquals(
                    7,
                    jdbc.queryForObject(
                            "SELECT COUNT(*) FROM " + qualifiedSchema
                                    + ".javara_permissions",
                            Integer.class));
            assertEquals(
                    0,
                    jdbc.queryForObject(
                            "SELECT COUNT(*) FROM " + qualifiedSchema
                                    + ".javara_user_role_assignments",
                            Integer.class));
            assertEquals(
                    0,
                    jdbc.queryForObject(
                            """
                            SELECT COUNT(*)
                            FROM information_schema.columns
                            WHERE table_schema = ?
                              AND table_name = 'javara_users'
                              AND column_name = 'role'
                            """,
                            Integer.class,
                            schema));
            for (String legacyName : List.of(
                    "admin_password_reset_audit",
                    "email_verification_tokens",
                    "mfa_challenges",
                    "oauth2_authorization",
                    "oauth2_authorization_consent",
                    "oauth2_registered_client",
                    "password_reset_tokens",
                    "permissions",
                    "refresh_tokens",
                    "tenant_memberships",
                    "tenants",
                    "user_compromised_password_hashes",
                    "user_credentials",
                    "user_entities",
                    "user_mfa_methods",
                    "user_role_assignments",
                    "user_role_details",
                    "user_roles",
                    "users")) {
                assertNull(
                        jdbc.queryForObject(
                                "SELECT to_regclass(?)",
                                String.class,
                                schema + "." + legacyName),
                        "Unprefixed table should not remain: " + legacyName);
            }
        } finally {
            jdbc.execute("DROP SCHEMA IF EXISTS " + qualifiedSchema + " CASCADE");
        }
    }

    @Test
    void developmentRoleSeedIsRepeatableAndDoesNotAssignTheRole() throws Exception {
        String schema = "role_seed_test_" + UUID.randomUUID().toString().replace("-", "");
        String qualifiedSchema = "\"" + schema + "\"";
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        FileSystemResource seedFile = new FileSystemResource(
                Path.of("examples/postgres/authorization/seed-dev.sql"));

        try {
            migrate(schema, "8");
            try (var connection = dataSource.getConnection()) {
                String originalSchema = connection.getSchema();
                connection.setSchema(schema);
                try {
                    ScriptUtils.executeSqlScript(connection, seedFile);
                    ScriptUtils.executeSqlScript(connection, seedFile);
                } finally {
                    connection.setSchema(originalSchema);
                }
            }

            assertEquals(
                    1,
                    jdbc.queryForObject(
                            "SELECT COUNT(*) FROM " + qualifiedSchema
                                    + ".javara_user_roles WHERE role_key = 'ACCOUNT_READER'",
                            Integer.class));
            assertEquals(
                    1,
                    jdbc.queryForObject(
                            """
                            SELECT COUNT(*)
                            FROM %s.javara_user_role_details detail
                            JOIN %s.javara_user_roles role_definition
                              ON role_definition.id = detail.role_id
                            WHERE role_definition.role_key = 'ACCOUNT_READER'
                              AND detail.permission_key = 'users:read'
                            """.formatted(qualifiedSchema, qualifiedSchema),
                            Integer.class));
            assertEquals(
                    0,
                    jdbc.queryForObject(
                            """
                            SELECT COUNT(*)
                            FROM %s.javara_user_role_assignments assignment
                            JOIN %s.javara_user_roles role_definition
                              ON role_definition.id = assignment.role_id
                            WHERE role_definition.role_key = 'ACCOUNT_READER'
                            """.formatted(qualifiedSchema, qualifiedSchema),
                            Integer.class));
        } finally {
            jdbc.execute("DROP SCHEMA IF EXISTS " + qualifiedSchema + " CASCADE");
        }
    }

    @Test
    void v9CreatesTenantScopedIndexedRoleAuditEventTable() {
        String schema = "role_audit_test_" + UUID.randomUUID().toString().replace("-", "");
        String qualifiedSchema = "\"" + schema + "\"";
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);

        try {
            migrate(schema, "9");

            assertEquals(
                    10,
                    jdbc.queryForObject(
                            """
                            SELECT COUNT(*)
                            FROM information_schema.columns
                            WHERE table_schema = ?
                              AND table_name = 'javara_role_audit_events'
                            """,
                            Integer.class,
                            schema));
            assertEquals(
                    5,
                    jdbc.queryForObject(
                            """
                            SELECT COUNT(*)
                            FROM pg_indexes
                            WHERE schemaname = ?
                              AND tablename = 'javara_role_audit_events'
                            """,
                            Integer.class,
                            schema));
            assertEquals(
                    1,
                    jdbc.queryForObject(
                            """
                            SELECT COUNT(*)
                            FROM information_schema.columns
                            WHERE table_schema = ?
                              AND table_name = 'javara_role_audit_events'
                              AND column_name = 'tenant_id'
                              AND is_nullable = 'NO'
                            """,
                            Integer.class,
                            schema));
            assertNull(
                    jdbc.queryForObject(
                            "SELECT to_regclass(?)",
                            String.class,
                            schema + ".role_audit_events"));
        } finally {
            jdbc.execute("DROP SCHEMA IF EXISTS " + qualifiedSchema + " CASCADE");
        }
    }

    @Test
    void v10DefaultsTenantsToGlobalIdentityAndAdminInvitations() {
        String schema = "tenant_identity_test_"
                + UUID.randomUUID().toString().replace("-", "");
        String qualifiedSchema = "\"" + schema + "\"";
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);

        try {
            migrate(schema, "10");

            assertEquals(
                    "GLOBAL",
                    jdbc.queryForObject(
                            "SELECT identity_model FROM " + qualifiedSchema
                                    + ".javara_tenants WHERE tenant_key = 'default'",
                            String.class));
            assertEquals(
                    "ADMIN_INVITE",
                    jdbc.queryForObject(
                            "SELECT registration_policy FROM " + qualifiedSchema
                                    + ".javara_tenants WHERE tenant_key = 'default'",
                            String.class));

            UUID tenantId = jdbc.queryForObject(
                    "SELECT id FROM " + qualifiedSchema
                            + ".javara_tenants WHERE tenant_key = 'default'",
                    UUID.class);
            jdbc.update(
                    "INSERT INTO " + qualifiedSchema
                            + ".javara_tenant_invitations "
                            + "(tenant_id, email, token_hash, expires_at) "
                            + "VALUES (?, ?, ?, CURRENT_TIMESTAMP + INTERVAL '1 day')",
                    tenantId,
                    "invited@example.test",
                    "a".repeat(64));

            assertThrows(
                    DataAccessException.class,
                    () -> jdbc.update(
                            "UPDATE " + qualifiedSchema
                                    + ".javara_tenants SET identity_model = 'TENANT_LOCAL' "
                                    + "WHERE id = ?",
                            tenantId));

            UUID memberTenantId = UUID.randomUUID();
            UUID userId = UUID.randomUUID();
            jdbc.update(
                    "INSERT INTO " + qualifiedSchema
                            + ".javara_tenants (id, tenant_key, display_name) "
                            + "VALUES (?, ?, ?)",
                    memberTenantId,
                    "member-tenant",
                    "Member tenant");
            jdbc.update(
                    "INSERT INTO " + qualifiedSchema
                            + ".javara_users (id, email, password) VALUES (?, ?, ?)",
                    userId,
                    "member@example.test",
                    "not-a-real-password");
            jdbc.update(
                    "INSERT INTO " + qualifiedSchema
                            + ".javara_tenant_memberships (user_id, tenant_id) VALUES (?, ?)",
                    userId,
                    memberTenantId);
            assertThrows(
                    DataAccessException.class,
                    () -> jdbc.update(
                            "UPDATE " + qualifiedSchema
                                    + ".javara_tenants SET identity_model = 'TENANT_LOCAL' "
                                    + "WHERE id = ?",
                            memberTenantId));
        } finally {
            jdbc.execute("DROP SCHEMA IF EXISTS " + qualifiedSchema + " CASCADE");
        }
    }

    @Test
    void v11SeparatesPlatformRoleManagementFromTenantRoleAssignment() {
        String schema = "platform_role_admin_test_"
                + UUID.randomUUID().toString().replace("-", "");
        String qualifiedSchema = "\"" + schema + "\"";
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);

        try {
            migrate(schema, "11");

            assertEquals(
                    1,
                    jdbc.queryForObject(
                            "SELECT COUNT(*) FROM " + qualifiedSchema
                                    + ".javara_permissions WHERE permission_key = 'roles:assign'",
                            Integer.class));
            assertEquals(
                    0,
                    jdbc.queryForObject(
                            "SELECT COUNT(*) FROM " + qualifiedSchema
                                    + ".javara_permissions WHERE permission_key = 'roles:manage'",
                            Integer.class));
            assertEquals(
                    1,
                    jdbc.queryForObject(
                            """
                            SELECT COUNT(*)
                            FROM %s.javara_user_role_details detail
                            JOIN %s.javara_user_roles role_definition
                              ON role_definition.id = detail.role_id
                            WHERE role_definition.role_key = 'TENANT_ADMIN'
                              AND role_definition.system_managed = TRUE
                              AND detail.permission_key = 'roles:assign'
                            """.formatted(qualifiedSchema, qualifiedSchema),
                            Integer.class));
            assertEquals(
                    schema + ".javara_platform_administrators",
                    jdbc.queryForObject(
                            "SELECT to_regclass(?)",
                            String.class,
                            schema + ".javara_platform_administrators"));
        } finally {
            jdbc.execute("DROP SCHEMA IF EXISTS " + qualifiedSchema + " CASCADE");
        }
    }

    @Test
    void v10CreatesInvitationsWithUserAsTheDefaultRole() {
        String schema = "tenant_invitation_role_test_"
                + UUID.randomUUID().toString().replace("-", "");
        String qualifiedSchema = "\"" + schema + "\"";
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);

        try {
            migrate(schema, "10");
            UUID tenantId = jdbc.queryForObject(
                    "SELECT id FROM " + qualifiedSchema
                            + ".javara_tenants WHERE tenant_key = 'default'",
                    UUID.class);
            jdbc.update(
                    "INSERT INTO " + qualifiedSchema
                            + ".javara_tenant_invitations "
                            + "(tenant_id, email, token_hash, expires_at) "
                            + "VALUES (?, ?, ?, CURRENT_TIMESTAMP + INTERVAL '1 day')",
                    tenantId,
                    "member@example.test",
                    "b".repeat(64));

            assertEquals(
                    "USER",
                    jdbc.queryForObject(
                            "SELECT role_key FROM " + qualifiedSchema
                                    + ".javara_tenant_invitations WHERE email = ?",
                            String.class,
                            "member@example.test"));
        } finally {
            jdbc.execute("DROP SCHEMA IF EXISTS " + qualifiedSchema + " CASCADE");
        }
    }

    @Test
    void v12CreatesASeparatePlatformRoleAuditTable() {
        String schema = "platform_role_audit_test_"
                + UUID.randomUUID().toString().replace("-", "");
        String qualifiedSchema = "\"" + schema + "\"";
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);

        try {
            migrate(schema, "12");

            assertEquals(
                    schema + ".javara_platform_role_audit_events",
                    jdbc.queryForObject(
                            "SELECT to_regclass(?)",
                            String.class,
                            schema + ".javara_platform_role_audit_events"));
            assertEquals(
                    1,
                    jdbc.queryForObject(
                            """
                            SELECT COUNT(*)
                            FROM information_schema.columns
                            WHERE table_schema = ?
                              AND table_name = 'javara_platform_role_audit_events'
                              AND column_name = 'actor_type'
                              AND is_nullable = 'NO'
                            """,
                            Integer.class,
                            schema));
        } finally {
            jdbc.execute("DROP SCHEMA IF EXISTS " + qualifiedSchema + " CASCADE");
        }
    }

    @Test
    void v13CreatesTenantScopedMembershipAuditStorage() {
        String schema = "membership_audit_test_"
                + UUID.randomUUID().toString().replace("-", "");
        String qualifiedSchema = "\"" + schema + "\"";
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);

        try {
            migrate(schema, "13");

            assertEquals(
                    schema + ".javara_tenant_membership_audit_events",
                    jdbc.queryForObject(
                            "SELECT to_regclass(?)",
                            String.class,
                            schema + ".javara_tenant_membership_audit_events"));
            assertEquals(
                    1,
                    jdbc.queryForObject(
                            """
                            SELECT COUNT(*)
                            FROM pg_indexes
                            WHERE schemaname = ?
                              AND indexname = 'idx_tenant_membership_audit_tenant_occurred'
                            """,
                            Integer.class,
                            schema));
        } finally {
            jdbc.execute("DROP SCHEMA IF EXISTS " + qualifiedSchema + " CASCADE");
        }
    }

    @Test
    void tenantSetupBindsInvitationTimestampsForPostgres() {
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        EmailNotificationService emailNotifications = mock(EmailNotificationService.class);
        TenantScopeService tenantScopeService = mock(TenantScopeService.class);
        when(emailNotifications.isEnabled()).thenReturn(true);
        when(tenantScopeService.isSharedMode()).thenReturn(true);
        String tenantKey = "invite-" + UUID.randomUUID().toString().replace("-", "");

        TenantInvitationService invitationService = new TenantInvitationService(
                jdbc,
                mock(UserRepository.class),
                mock(UserRoleService.class),
                tenantScopeService,
                new PasswordHashService("ARGON2"),
                mock(PasswordPolicyService.class),
                emailNotifications,
                Clock.fixed(Instant.parse("2026-11-29T00:00:00Z"), ZoneOffset.UTC));

        try {
            UUID tenantId = invitationService.provisionTenant(
                    tenantKey,
                    "Timestamp binding test",
                    TenantIdentityModel.GLOBAL,
                    TenantRegistrationPolicy.ADMIN_INVITE,
                    "tenant-admin@example.test");

            assertEquals(
                    1,
                    jdbc.queryForObject(
                            """
                            SELECT COUNT(*)
                            FROM javara_tenant_invitations
                            WHERE tenant_id = ?
                              AND expires_at = TIMESTAMPTZ '2026-12-06 00:00:00+00'
                            """,
                            Integer.class,
                            tenantId));
            verify(emailNotifications).tenantInvitation(
                    eq("tenant-admin@example.test"),
                    eq("Timestamp binding test"),
                    eq("TENANT_ADMIN"),
                    anyString(),
                    eq(Duration.ofDays(7)));
        } finally {
            jdbc.update("DELETE FROM javara_tenants WHERE tenant_key = ?", tenantKey);
        }
    }

    @Test
    void tenantLocalIdentityAllowsSameEmailAcrossTenants() throws Exception {
        String schema = "tenant_local_identity_test_"
                + UUID.randomUUID().toString().replace("-", "");
        String qualifiedSchema = "\"" + schema + "\"";
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        String email = "shared-email@example.test";
        UUID tenantOne = UUID.randomUUID();
        UUID tenantTwo = UUID.randomUUID();

        try {
            migrate(schema, "11");
            jdbc.update(
                    "INSERT INTO " + qualifiedSchema
                            + ".javara_tenants (id, tenant_key, display_name, identity_model) "
                            + "VALUES (?, ?, ?, 'TENANT_LOCAL')",
                    tenantOne,
                    "tenant-one",
                    "Tenant One");
            jdbc.update(
                    "INSERT INTO " + qualifiedSchema
                            + ".javara_tenants (id, tenant_key, display_name, identity_model) "
                            + "VALUES (?, ?, ?, 'TENANT_LOCAL')",
                    tenantTwo,
                    "tenant-two",
                    "Tenant Two");

            insertLocalAccount(schema, UUID.randomUUID(), tenantOne, email);
            insertLocalAccount(schema, UUID.randomUUID(), tenantTwo, email);

            assertEquals(
                    2,
                    jdbc.queryForObject(
                            "SELECT COUNT(*) FROM " + qualifiedSchema
                                    + ".javara_users WHERE email = ?",
                            Integer.class,
                            email));
            assertThrows(
                    DataAccessException.class,
                    () -> jdbc.update(
                            "INSERT INTO " + qualifiedSchema
                                    + ".javara_users (id, email, password, identity_tenant_id) "
                                    + "VALUES (?, ?, ?, ?)",
                            UUID.randomUUID(),
                            email,
                            "not-a-real-password",
                            tenantOne));
        } finally {
            jdbc.execute("DROP SCHEMA IF EXISTS " + qualifiedSchema + " CASCADE");
        }
    }

    private void insertLocalAccount(String schema, UUID userId, UUID tenantId, String email)
            throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            String originalSchema = connection.getSchema();
            boolean originalAutoCommit = connection.getAutoCommit();
            try {
                connection.setSchema(schema);
                connection.setAutoCommit(false);
                try (PreparedStatement userInsert = connection.prepareStatement(
                                """
                                INSERT INTO javara_users (id, email, password, identity_tenant_id)
                                VALUES (?, ?, ?, ?)
                                """);
                        PreparedStatement membershipInsert = connection.prepareStatement(
                                """
                                INSERT INTO javara_tenant_memberships (user_id, tenant_id)
                                VALUES (?, ?)
                                """)) {
                    userInsert.setObject(1, userId);
                    userInsert.setString(2, email);
                    userInsert.setString(3, "not-a-real-password");
                    userInsert.setObject(4, tenantId);
                    userInsert.executeUpdate();
                    membershipInsert.setObject(1, userId);
                    membershipInsert.setObject(2, tenantId);
                    membershipInsert.executeUpdate();
                    connection.commit();
                } catch (SQLException | RuntimeException exception) {
                    try {
                        connection.rollback();
                    } catch (SQLException rollbackException) {
                        exception.addSuppressed(rollbackException);
                    }
                    throw exception;
                }
            } finally {
                try {
                    connection.setAutoCommit(originalAutoCommit);
                } finally {
                    connection.setSchema(originalSchema);
                }
            }
        }
    }

    private void migrate(String schema, String targetVersion) {
        Flyway.configure()
                .dataSource(dataSource)
                .schemas(schema)
                .defaultSchema(schema)
                .locations("classpath:db/migration")
                .target(MigrationVersion.fromVersion(targetVersion))
                .load()
                .migrate();
    }
}