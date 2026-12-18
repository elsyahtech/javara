package com.elsyah.tech.javara.core;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import com.elsyah.tech.javara.app.AppBoundaryScanProbe;
import com.elsyah.tech.javara.core.repository.authorization.MembershipRoleAssignmentRepository;
import com.elsyah.tech.javara.core.repository.authorization.TenantRoleRepository;
import com.elsyah.tech.javara.core.repository.tenancy.TenantMembershipRepository;
import com.elsyah.tech.javara.core.service.security.RateLimitCounter;
import com.elsyah.tech.javara.core.testsupport.PostgresRedisTestSupport;

@SpringBootTest(properties = {
		"app.security.jwt.signing-key=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
		"app.security.rate-limits.key-hmac-secret=integration-test-rate-limit-key-with-32-bytes",
		"app.security.bootstrap-admin.enabled=true",
		"app.security.bootstrap-admin.email=bootstrap@example.test",
		"app.security.bootstrap-admin.password=bootstrap-password-123",
		"app.features.rate-limiting=true",
		"javara.config.modules-directory=target/test-config/modules"
})
class JavaraApplicationTests extends PostgresRedisTestSupport {

	@Autowired
	private RateLimitCounter rateLimitCounter;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private MembershipRoleAssignmentRepository assignmentRepository;

	@Autowired
	private TenantRoleRepository tenantRoleRepository;

	@Autowired
	private TenantMembershipRepository tenantMembershipRepository;

	@Autowired
	private AppBoundaryScanProbe appBoundaryScanProbe;

	@Test
	void contextLoads() {
	}

	@Test
	void applicationScansAdopterAppNamespace() {
		assertNotNull(appBoundaryScanProbe);
	}

	@Test
	void redisRateLimitCounterAppliesAtomicFixedWindowLimit() {
		String key = "integration:" + UUID.randomUUID();

		RateLimitCounter.Decision first = rateLimitCounter.consume(key, 1, Duration.ofMinutes(1));
		RateLimitCounter.Decision second = rateLimitCounter.consume(key, 1, Duration.ofMinutes(1));

		assertTrue(first.allowed());
		assertFalse(second.allowed());
		assertTrue(second.retryAfterSeconds() > 0);
	}

	@Test
	@Transactional
	void permissionAndResourceScopeQueriesRequireActiveSameTenantGrant() {
		UUID accountId = UUID.randomUUID();
		UUID tenantId = UUID.randomUUID();
		UUID otherTenantId = UUID.randomUUID();
		UUID roleId = UUID.randomUUID();
		String permission = "integration:resource:read";
		String suffix = UUID.randomUUID().toString();

		jdbcTemplate.update("""
				INSERT INTO javara_tenants (tenant_id, tenant_key, display_name, time_zone, identity_model, status)
				VALUES (?, ?, ?, 'UTC', 'GLOBAL', 'ACTIVE')
				""", tenantId, "tenant-" + suffix, "Tenant " + suffix);
		jdbcTemplate.update("""
				INSERT INTO javara_tenants (tenant_id, tenant_key, display_name, time_zone, identity_model, status)
				VALUES (?, ?, ?, 'UTC', 'GLOBAL', 'ACTIVE')
				""", otherTenantId, "other-" + suffix, "Other " + suffix);
		jdbcTemplate.update("""
				INSERT INTO javara_user_accounts
					(account_id, email, authentication_source, status)
				VALUES (?, ?, 'EXTERNAL', 'ACTIVE')
				""", accountId, "user-" + suffix + "@example.test");
		jdbcTemplate.update("""
				INSERT INTO javara_tenant_memberships (account_id, tenant_id, status)
				VALUES (?, ?, 'ACTIVE')
				""", accountId, tenantId);
		jdbcTemplate.update("""
				INSERT INTO javara_tenant_roles (role_id, tenant_id, role_key, name, status)
				VALUES (?, ?, ?, 'Integration role', 'ACTIVE')
				""", roleId, tenantId, "role-" + suffix);
		jdbcTemplate.update("""
				INSERT INTO javara_permissions (permission_key, description, status)
				VALUES (?, 'Integration permission', 'ACTIVE')
				""", permission);
		jdbcTemplate.update("""
				INSERT INTO javara_tenant_role_permissions (role_id, permission_key)
				VALUES (?, ?)
				""", roleId, permission);
		jdbcTemplate.update("""
				INSERT INTO javara_membership_role_assignments
					(account_id, tenant_id, role_id, assigned_by)
				VALUES (?, ?, ?, ?)
				""", accountId, tenantId, roleId, accountId);

		assertTrue(assignmentRepository.existsActivePermission(accountId, tenantId, permission));
		assertFalse(assignmentRepository.existsActivePermission(accountId, otherTenantId, permission));
		jdbcTemplate.update(
				"UPDATE javara_permissions SET status = 'DISABLED' WHERE permission_key = ?",
				permission);
		assertFalse(assignmentRepository.existsActivePermission(accountId, tenantId, permission));
		assertTrue(tenantRoleRepository.existsActiveRoleInTenant(roleId, tenantId));
		assertFalse(tenantRoleRepository.existsActiveRoleInTenant(roleId, otherTenantId));
		assertTrue(tenantMembershipRepository.existsActiveMembershipResourceInTenant(
				accountId, tenantId,
				com.elsyah.tech.javara.core.entity.tenancy.TenantMembershipEntity.Status.ACTIVE));
		assertFalse(tenantMembershipRepository.existsActiveMembershipResourceInTenant(
				accountId, otherTenantId,
				com.elsyah.tech.javara.core.entity.tenancy.TenantMembershipEntity.Status.ACTIVE));
	}

}
