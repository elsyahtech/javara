package com.elsyah.tech.javara.core.filter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.servlet.DispatcherType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import com.elsyah.tech.javara.core.config.TenantContextProperties;
import com.elsyah.tech.javara.core.entity.installation.InstallationSettingEntity;
import com.elsyah.tech.javara.core.entity.tenancy.TenantEntity;
import com.elsyah.tech.javara.core.filter.TenantContext;
import com.elsyah.tech.javara.core.filter.TenantContextFilter;
import com.elsyah.tech.javara.core.repository.installation.InstallationSettingRepository;
import com.elsyah.tech.javara.core.repository.tenancy.TenantMembershipRepository;
import com.elsyah.tech.javara.core.repository.tenancy.TenantRepository;

import tools.jackson.databind.ObjectMapper;

class TenantContextFilterTests {

	private static final UUID TENANT_ID = UUID.fromString("6e1d157e-27a5-4baa-90e0-71512517f701");
	private static final UUID ACCOUNT_ID = UUID.fromString("cfe9dc49-bac1-4bb8-82f6-9934eb3dbd1c");

	@Mock
	private InstallationSettingRepository installationSettingRepository;

	@Mock
	private TenantRepository tenantRepository;

	@Mock
	private TenantMembershipRepository tenantMembershipRepository;

	private AutoCloseable mocks;
	private TenantContextFilter filter;
	private final ObjectMapper objectMapper = new ObjectMapper();

	@BeforeEach
	void setUp() {
		mocks = MockitoAnnotations.openMocks(this);
		filter = new TenantContextFilter(
				installationSettingRepository,
				tenantRepository,
				tenantMembershipRepository,
				objectMapper,
				new TenantContextProperties(List.of("/api/v1/tenant/**")));
		SecurityContextHolder.getContext().setAuthentication(
				UsernamePasswordAuthenticationToken.authenticated(ACCOUNT_ID.toString(), null, List.of()));
	}

	@AfterEach
	void tearDown() throws Exception {
		SecurityContextHolder.clearContext();
		MDC.clear();
		mocks.close();
	}

	@Test
	void singleModeRejectsTenantHeaderBeforeLookingUpTenant() throws Exception {
		when(installationSettingRepository.findById(InstallationSettingEntity.SINGLETON_ID))
				.thenReturn(Optional.of(new InstallationSettingEntity(
						InstallationSettingEntity.TenancyMode.SINGLE)));
		MockHttpServletRequest request = request();
		request.addHeader("X-Tenant-Key", "provided-key");
		MockHttpServletResponse response = new MockHttpServletResponse();

		filter.doFilter(request, response, (servletRequest, servletResponse) -> {
		});

		assertEquals(HttpStatus.BAD_REQUEST.value(), response.getStatus());
		assertEquals("TENANT_HEADER_NOT_ALLOWED", errorCode(response));
		verify(tenantRepository, never()).findAllByStatus(TenantEntity.Status.ACTIVE);
	}

	@Test
	void sharedModeRequiresTenantHeader() throws Exception {
		when(installationSettingRepository.findById(InstallationSettingEntity.SINGLETON_ID))
				.thenReturn(Optional.of(new InstallationSettingEntity(
						InstallationSettingEntity.TenancyMode.SHARED)));
		MockHttpServletResponse response = new MockHttpServletResponse();

		filter.doFilter(request(), response, (servletRequest, servletResponse) -> {
		});

		assertEquals(HttpStatus.BAD_REQUEST.value(), response.getStatus());
		assertEquals("TENANT_CONTEXT_REQUIRED", errorCode(response));
		verify(tenantRepository, never()).findByTenantKeyAndStatus(
				org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.any());
	}

	@Test
	void sharedModeAddsResolvedTenantContextForAuthenticatedRequest() throws Exception {
		TenantEntity tenant = tenant();
		when(installationSettingRepository.findById(InstallationSettingEntity.SINGLETON_ID))
				.thenReturn(Optional.of(new InstallationSettingEntity(
						InstallationSettingEntity.TenancyMode.SHARED)));
		when(tenantRepository.findByTenantKeyAndStatus("tenant-key", TenantEntity.Status.ACTIVE))
				.thenReturn(Optional.of(tenant));
		when(tenantMembershipRepository.existsActiveMembership(ACCOUNT_ID, TENANT_ID))
				.thenReturn(true);
		MockHttpServletRequest request = request();
		request.addHeader("X-Tenant-Key", "tenant-key");
		MockHttpServletResponse response = new MockHttpServletResponse();

		filter.doFilter(request, response, (servletRequest, servletResponse) -> {
			TenantContext context = (TenantContext) request.getAttribute(
					TenantContextFilter.TENANT_CONTEXT_ATTRIBUTE);
			assertEquals(TENANT_ID, context.tenantId());
			assertEquals("Asia/Jakarta", context.timeZone());
			assertEquals(TENANT_ID.toString(), MDC.get(TenantContextFilter.MDC_KEY));
		});

		assertEquals(HttpStatus.OK.value(), response.getStatus());
		assertNull(MDC.get(TenantContextFilter.MDC_KEY));
	}

	@Test
	void sharedModeRejectsTenantWithoutActiveMembership() throws Exception {
		when(installationSettingRepository.findById(InstallationSettingEntity.SINGLETON_ID))
				.thenReturn(Optional.of(new InstallationSettingEntity(
						InstallationSettingEntity.TenancyMode.SHARED)));
		TenantEntity tenant = tenant();
		when(tenantRepository.findByTenantKeyAndStatus("tenant-key", TenantEntity.Status.ACTIVE))
				.thenReturn(Optional.of(tenant));
		when(tenantMembershipRepository.existsActiveMembership(ACCOUNT_ID, TENANT_ID))
				.thenReturn(false);
		MockHttpServletRequest request = request();
		request.addHeader("X-Tenant-Key", "tenant-key");
		MockHttpServletResponse response = new MockHttpServletResponse();

		filter.doFilter(request, response, (servletRequest, servletResponse) -> {
			throw new AssertionError("A tenant without active membership must be rejected");
		});

		assertEquals(HttpStatus.NOT_FOUND.value(), response.getStatus());
		assertEquals("TENANT_NOT_FOUND", errorCode(response));
	}

	@Test
	void errorDispatchRestoresSavedContextWithoutResolvingTenantAgain() throws Exception {
		MockHttpServletRequest request = new MockHttpServletRequest();
		request.setRequestURI("/error");
		request.setDispatcherType(DispatcherType.ERROR);
		request.setAttribute(TenantContextFilter.TENANT_CONTEXT_ATTRIBUTE,
				new TenantContext(TENANT_ID, "Asia/Jakarta"));
		MockHttpServletResponse response = new MockHttpServletResponse();

		filter.doFilter(request, response, (servletRequest, servletResponse) ->
				assertEquals(TENANT_ID.toString(), MDC.get(TenantContextFilter.MDC_KEY)));

		verifyNoInteractions(installationSettingRepository, tenantRepository, tenantMembershipRepository);
		assertNull(MDC.get(TenantContextFilter.MDC_KEY));
	}

	@Test
	void asyncDispatchRestoresSavedContextWithoutResolvingTenantAgain() throws Exception {
		MockHttpServletRequest request = new MockHttpServletRequest();
		request.setRequestURI("/async");
		request.setDispatcherType(DispatcherType.ASYNC);
		request.setAttribute(TenantContextFilter.TENANT_CONTEXT_ATTRIBUTE,
				new TenantContext(TENANT_ID, "Asia/Jakarta"));
		MockHttpServletResponse response = new MockHttpServletResponse();

		filter.doFilter(request, response, (servletRequest, servletResponse) ->
				assertEquals(TENANT_ID.toString(), MDC.get(TenantContextFilter.MDC_KEY)));

		verifyNoInteractions(installationSettingRepository, tenantRepository, tenantMembershipRepository);
		assertNull(MDC.get(TenantContextFilter.MDC_KEY));
	}

	private static MockHttpServletRequest request() {
		MockHttpServletRequest request = new MockHttpServletRequest();
		request.setRequestURI("/api/v1/tenant/resources");
		return request;
	}

	private static TenantEntity tenant() {
		TenantEntity tenant = org.mockito.Mockito.mock(TenantEntity.class);
		when(tenant.getTenantId()).thenReturn(TENANT_ID);
		when(tenant.getTenantKey()).thenReturn("tenant-key");
		when(tenant.getTimeZone()).thenReturn("Asia/Jakarta");
		return tenant;
	}

	private String errorCode(MockHttpServletResponse response) throws Exception {
		return objectMapper.readTree(response.getContentAsByteArray()).get("error").asString();
	}
}
