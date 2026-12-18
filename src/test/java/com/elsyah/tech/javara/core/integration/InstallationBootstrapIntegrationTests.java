package com.elsyah.tech.javara.core.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import com.elsyah.tech.javara.core.config.JavaraProperties;
import com.elsyah.tech.javara.core.service.bootstrap.InstallationBootstrapService;
import com.elsyah.tech.javara.core.service.bootstrap.InstallationBootstrapService.BootstrapCommand;
import com.elsyah.tech.javara.core.service.bootstrap.InstallationBootstrapService.InitializationResult;
import com.elsyah.tech.javara.core.testsupport.PostgresRedisTestSupport;

@SpringBootTest(properties = {
		"app.security.jwt.signing-key=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
		"app.security.bootstrap-admin.enabled=true",
		"app.security.bootstrap-admin.email=bootstrap@example.test",
		"app.security.bootstrap-admin.password=bootstrap-password-123",
		"javara.config.modules-directory=target/test-config/modules"
})
class InstallationBootstrapIntegrationTests extends PostgresRedisTestSupport {

	private static final String BOOTSTRAP_PASSWORD = "bootstrap-password-123";

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private InstallationBootstrapService bootstrapService;

	@BeforeEach
	void clearInstallationData() {
		jdbcTemplate.execute(
				"TRUNCATE TABLE javara_installation_settings, javara_tenants, javara_user_accounts CASCADE");
	}

	@Test
	void initializesSingleTenantAndPreservesItOnRerun() {
		BootstrapCommand command = command(
				JavaraProperties.TenancyMode.SINGLE,
				JavaraProperties.PasswordHashAlgorithm.BCRYPT,
				"admin@example.test",
				BOOTSTRAP_PASSWORD);

		assertEquals(InitializationResult.INITIALIZED, bootstrapService.initialize(command));

		assertEquals("SINGLE", jdbcTemplate.queryForObject(
				"SELECT tenancy_mode FROM javara_installation_settings", String.class));
		assertEquals("Asia/Jakarta", jdbcTemplate.queryForObject(
				"SELECT default_tenant_time_zone FROM javara_installation_settings", String.class));
		assertEquals(1, count("javara_user_accounts"));
		assertEquals(1, count("javara_platform_administrators"));
		assertEquals(1, count("javara_tenants"));
		assertEquals(1, count("javara_tenant_memberships"));
		assertEquals(1, count("javara_tenant_roles"));
		assertEquals(1, count("javara_membership_role_assignments"));

		String passwordHash = jdbcTemplate.queryForObject(
				"SELECT password_hash FROM javara_user_accounts", String.class);
		assertNotEquals(BOOTSTRAP_PASSWORD, passwordHash);
		assertTrue(new BCryptPasswordEncoder().matches(BOOTSTRAP_PASSWORD, passwordHash));
		assertEquals("TENANT_ADMIN", jdbcTemplate.queryForObject(
				"SELECT role_key FROM javara_tenant_roles", String.class));
		assertEquals("JAVARA Test", jdbcTemplate.queryForObject(
				"SELECT display_name FROM javara_tenants", String.class));
		assertEquals("Asia/Jakarta", jdbcTemplate.queryForObject(
				"SELECT time_zone FROM javara_tenants", String.class));

		String originalTenantKey = jdbcTemplate.queryForObject(
				"SELECT tenant_key FROM javara_tenants", String.class);
		BootstrapCommand changedConfiguration = new BootstrapCommand(
				"JAVARA Replacement",
				"UTC",
				JavaraProperties.TenancyMode.SHARED,
				JavaraProperties.PasswordHashAlgorithm.ARGON2,
				false,
				"",
				"");

		assertEquals(InitializationResult.ALREADY_INITIALIZED,
				bootstrapService.initialize(changedConfiguration));
		assertEquals("SINGLE", jdbcTemplate.queryForObject(
				"SELECT tenancy_mode FROM javara_installation_settings", String.class));
		assertEquals(originalTenantKey, jdbcTemplate.queryForObject(
				"SELECT tenant_key FROM javara_tenants", String.class));
		assertEquals("admin@example.test", jdbcTemplate.queryForObject(
				"SELECT email FROM javara_user_accounts", String.class));
		assertEquals(1, count("javara_user_accounts"));
	}

	@Test
	void initializesSharedModeWithoutCreatingTenantMembershipOrTenantRole() {
		String password = "argon2-bootstrap-password-123";
		assertEquals(InitializationResult.INITIALIZED, bootstrapService.initialize(command(
				JavaraProperties.TenancyMode.SHARED,
				JavaraProperties.PasswordHashAlgorithm.ARGON2,
				"platform-admin@example.test",
				password)));

		assertEquals("SHARED", jdbcTemplate.queryForObject(
				"SELECT tenancy_mode FROM javara_installation_settings", String.class));
		assertEquals(1, count("javara_user_accounts"));
		assertEquals(1, count("javara_platform_administrators"));
		assertEquals(0, count("javara_tenants"));
		assertEquals(0, count("javara_tenant_memberships"));
		assertEquals(0, count("javara_tenant_roles"));
		assertEquals(0, count("javara_membership_role_assignments"));

		String passwordHash = jdbcTemplate.queryForObject(
				"SELECT password_hash FROM javara_user_accounts", String.class);
		assertNotEquals(password, passwordHash);
		assertTrue(Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8()
				.matches(password, passwordHash));
	}

	@Test
	void rejectsMissingBootstrapCredentialsWithoutCreatingPartialInstallation() {
		BootstrapCommand command = new BootstrapCommand(
				"JAVARA Test",
				"UTC",
				JavaraProperties.TenancyMode.SINGLE,
				JavaraProperties.PasswordHashAlgorithm.BCRYPT,
				false,
				"",
				"");

		IllegalStateException exception = assertThrows(
				IllegalStateException.class,
				() -> bootstrapService.initialize(command));

		assertTrue(exception.getMessage().contains("Bootstrap Admin credentials"));
		assertEquals(0, count("javara_installation_settings"));
		assertEquals(0, count("javara_user_accounts"));
		assertEquals(0, count("javara_tenants"));
	}

	private BootstrapCommand command(
			JavaraProperties.TenancyMode tenancyMode,
			JavaraProperties.PasswordHashAlgorithm algorithm,
			String email,
			String password) {
		return new BootstrapCommand(
				"JAVARA Test",
				"Asia/Jakarta",
				tenancyMode,
				algorithm,
				true,
				email,
				password);
	}

	private int count(String tableName) {
		return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + tableName, Integer.class);
	}
}
