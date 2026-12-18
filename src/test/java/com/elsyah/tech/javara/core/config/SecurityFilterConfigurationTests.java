package com.elsyah.tech.javara.core.config;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import java.time.Instant;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.elsyah.tech.javara.core.config.JavaraProperties;
import com.elsyah.tech.javara.core.config.SecurityFilterConfiguration;
import com.elsyah.tech.javara.core.entity.installation.InstallationSettingEntity;
import com.elsyah.tech.javara.core.entity.tenancy.TenantEntity;
import com.elsyah.tech.javara.core.repository.authorization.MembershipRoleAssignmentRepository;
import com.elsyah.tech.javara.core.repository.authorization.TenantRoleRepository;
import com.elsyah.tech.javara.core.repository.installation.InstallationSettingRepository;
import com.elsyah.tech.javara.core.repository.tenancy.TenantMembershipRepository;
import com.elsyah.tech.javara.core.repository.tenancy.TenantRepository;

@WebMvcTest
@Import({
		SecurityFilterConfiguration.class,
		SecurityFilterConfigurationTests.PropertiesConfiguration.class,
		SecurityFilterConfigurationTests.SecurityProbeController.class})
@TestPropertySource(properties = {
		"app.name=JAVARA",
		"app.time-zone=UTC",
		"app.email.smtp.host=localhost",
		"app.email.smtp.port=2525",
		"app.email.smtp.username=test",
		"app.email.smtp.password=test-secret",
		"app.email.smtp.sender=no-reply@example.test",
		"app.security.routes.public-paths[0]=/public-probe",
		"app.security.routes.authenticated-paths[0]=/authenticated-probe",
		"app.security.routes.authenticated-paths[1]=/permission-probe/{roleId}",
		"app.security.routes.permission-routes[0].method=GET",
		"app.security.routes.permission-routes[0].path=/permission-probe/{roleId}",
		"app.security.routes.permission-routes[0].permission=tenant:roles:read",
		"app.security.routes.permission-routes[0].resource-type=TENANT_ROLE",
		"app.security.routes.permission-routes[0].resource-id-variable=roleId",
		"app.security.tenant-context.tenant-scoped-paths[0]=/permission-probe/**",
		"app.features.resource-server=true",
		"app.web.cors.enabled=true",
		"app.web.cors.allowed-origins[0]=https://client.example.test"
})
class SecurityFilterConfigurationTests {
	private static final UUID ACCOUNT_ID =
			UUID.fromString("cfe9dc49-bac1-4bb8-82f6-9934eb3dbd1c");
	private static final UUID TENANT_ID =
			UUID.fromString("6e1d157e-27a5-4baa-90e0-71512517f701");
	private static final UUID ROLE_ID =
			UUID.fromString("c90a6b1f-ed48-43c7-982f-7c248dcdb537");

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private InstallationSettingRepository installationSettingRepository;

	@Autowired
	private TenantRepository tenantRepository;

	@Autowired
	private TenantMembershipRepository tenantMembershipRepository;

	@Autowired
	private MembershipRoleAssignmentRepository assignmentRepository;

	@Autowired
	private TenantRoleRepository roleRepository;

	@BeforeEach
	void setupTenantAuthorization() {
		reset(installationSettingRepository, tenantRepository, tenantMembershipRepository,
				assignmentRepository, roleRepository);
		TenantEntity tenant = mock(TenantEntity.class);
		when(tenant.getTenantId()).thenReturn(TENANT_ID);
		when(tenant.getTimeZone()).thenReturn("Asia/Jakarta");
		when(installationSettingRepository.findById(InstallationSettingEntity.SINGLETON_ID))
				.thenReturn(Optional.of(new InstallationSettingEntity(
						InstallationSettingEntity.TenancyMode.SINGLE)));
		when(tenantRepository.findAllByStatus(TenantEntity.Status.ACTIVE))
				.thenReturn(List.of(tenant));
		when(tenantMembershipRepository.existsActiveMembership(ACCOUNT_ID, TENANT_ID))
				.thenReturn(true);
		when(assignmentRepository.existsActivePermission(ACCOUNT_ID, TENANT_ID, "tenant:roles:read"))
				.thenReturn(true);
		when(roleRepository.existsActiveRoleInTenant(ROLE_ID, TENANT_ID))
				.thenReturn(true);
	}

	@Test
	void protectedRequestUsesStandardUnauthenticatedResponseAndRequestId() throws Exception {
		mockMvc.perform(get("/probe"))
				.andExpect(status().isUnauthorized())
				.andExpect(header().exists("X-Request-ID"))
				.andExpect(jsonPath("$.httpCode").value(401))
				.andExpect(jsonPath("$.success").value(false))
				.andExpect(jsonPath("$.error").value("UNAUTHENTICATED"));
	}

	@Test
	void corsPreflightAllowsOnlyConfiguredOrigin() throws Exception {
		mockMvc.perform(options("/probe")
						.header(HttpHeaders.ORIGIN, "https://client.example.test")
						.header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET"))
				.andExpect(status().isOk())
				.andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN,
						"https://client.example.test"));

		mockMvc.perform(options("/probe")
						.header(HttpHeaders.ORIGIN, "https://untrusted.example.test")
						.header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET"))
				.andExpect(status().isForbidden());
	}

	@Test
	void onlyExplicitlyConfiguredPublicRoutesAreAllowed() throws Exception {
		mockMvc.perform(get("/public-probe"))
				.andExpect(status().isOk())
				.andExpect(header().exists("X-Request-ID"));
	}

	@Test
	void authenticatedRoutesRequireJwtAuthentication() throws Exception {
		mockMvc.perform(get("/authenticated-probe"))
				.andExpect(status().isUnauthorized());

		mockMvc.perform(get("/authenticated-probe")
						.header(HttpHeaders.AUTHORIZATION, "Bearer accepted-test-token"))
				.andExpect(status().isOk());
	}

	@Test
	void tenantPermissionRouteRequiresGrantAndSameTenantResource() throws Exception {
		mockMvc.perform(get("/permission-probe/" + ROLE_ID)
						.header(HttpHeaders.AUTHORIZATION, "Bearer accepted-test-token"))
				.andExpect(status().isOk());

		when(roleRepository.existsActiveRoleInTenant(ROLE_ID, TENANT_ID)).thenReturn(false);
		mockMvc.perform(get("/permission-probe/" + ROLE_ID)
						.header(HttpHeaders.AUTHORIZATION, "Bearer accepted-test-token"))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.error").value("ACCESS_DENIED"));

		when(assignmentRepository.existsActivePermission(ACCOUNT_ID, TENANT_ID, "tenant:roles:read"))
				.thenReturn(false);
		mockMvc.perform(get("/permission-probe/" + ROLE_ID)
						.header(HttpHeaders.AUTHORIZATION, "Bearer accepted-test-token"))
				.andExpect(status().isForbidden());
	}

	@Test
	void permissionRouteDeniesUnconfiguredMethodsAndFailsClosedOnStorageFailure() throws Exception {
		mockMvc.perform(post("/permission-probe/" + ROLE_ID)
						.header(HttpHeaders.AUTHORIZATION, "Bearer accepted-test-token"))
				.andExpect(status().isForbidden());

		when(assignmentRepository.existsActivePermission(ACCOUNT_ID, TENANT_ID, "tenant:roles:read"))
				.thenThrow(new DataAccessResourceFailureException("authorization store unavailable"));
		mockMvc.perform(get("/permission-probe/" + ROLE_ID)
						.header(HttpHeaders.AUTHORIZATION, "Bearer accepted-test-token"))
				.andExpect(status().isServiceUnavailable())
				.andExpect(jsonPath("$.error").value("AUTHORIZATION_UNAVAILABLE"));
	}

	@RestController
	static class SecurityProbeController {
		@GetMapping("/probe")
		String probe() {
			return "ok";
		}

		@GetMapping("/public-probe")
		String publicProbe() {
			return "public";
		}

		@GetMapping("/authenticated-probe")
		String authenticatedProbe() {
			return "authenticated";
		}

		@GetMapping("/permission-probe/{roleId}")
		String permissionProbe() {
			return "permissioned";
		}
	}

	@Configuration(proxyBeanMethods = false)
	@EnableWebSecurity
	@EnableConfigurationProperties(JavaraProperties.class)
	static class PropertiesConfiguration {
		@Bean
		StringRedisTemplate testRedisTemplate() {
			return mock(StringRedisTemplate.class);
		}

		@Bean
		InstallationSettingRepository testInstallationSettingRepository() {
			return mock(InstallationSettingRepository.class);
		}

		@Bean
		TenantRepository testTenantRepository() {
			return mock(TenantRepository.class);
		}

		@Bean
		TenantMembershipRepository testTenantMembershipRepository() {
			return mock(TenantMembershipRepository.class);
		}

		@Bean
		MembershipRoleAssignmentRepository testMembershipRoleAssignmentRepository() {
			return mock(MembershipRoleAssignmentRepository.class);
		}

		@Bean
		TenantRoleRepository testTenantRoleRepository() {
			return mock(TenantRoleRepository.class);
		}

		@Bean
		JwtDecoder testJwtDecoder() {
			Instant now = Instant.now();
			return token -> Jwt.withTokenValue(token)
					.header("alg", "RS256")
					.subject(ACCOUNT_ID.toString())
					.claim("aud", "child-api")
					.issuer("https://issuer.example.test")
					.issuedAt(now)
					.expiresAt(now.plusSeconds(60))
					.build();
		}
	}
}
