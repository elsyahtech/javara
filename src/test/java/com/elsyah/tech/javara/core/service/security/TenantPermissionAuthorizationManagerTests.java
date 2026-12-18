package com.elsyah.tech.javara.core.service.security;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;

import com.elsyah.tech.javara.core.config.SecurityRouteProperties.PermissionRoute;
import com.elsyah.tech.javara.core.config.SecurityRouteProperties.ResourceType;
import com.elsyah.tech.javara.core.filter.TenantContext;
import com.elsyah.tech.javara.core.filter.TenantContextFilter;
import com.elsyah.tech.javara.core.repository.authorization.MembershipRoleAssignmentRepository;
import com.elsyah.tech.javara.core.repository.authorization.TenantRoleRepository;
import com.elsyah.tech.javara.core.repository.tenancy.TenantMembershipRepository;
import com.elsyah.tech.javara.core.service.security.TenantPermissionAuthorizationManager;

class TenantPermissionAuthorizationManagerTests {

	private static final UUID ACCOUNT_ID = UUID.fromString("cfe9dc49-bac1-4bb8-82f6-9934eb3dbd1c");
	private static final UUID TENANT_ID = UUID.fromString("6e1d157e-27a5-4baa-90e0-71512517f701");
	private static final UUID ROLE_ID = UUID.fromString("c90a6b1f-ed48-43c7-982f-7c248dcdb537");

	@Mock
	private MembershipRoleAssignmentRepository assignmentRepository;

	@Mock
	private TenantRoleRepository roleRepository;

	@Mock
	private TenantMembershipRepository membershipRepository;

	private AutoCloseable mocks;

	@BeforeEach
	void setUp() {
		mocks = MockitoAnnotations.openMocks(this);
	}

	@AfterEach
	void tearDown() throws Exception {
		mocks.close();
	}

	@Test
	void requiresExactPermissionAndTenantScopedResource() throws Exception {
		PermissionRoute route = new PermissionRoute(
				"GET", "/api/v1/tenant/roles/{roleId}", "tenant:roles:read",
				ResourceType.TENANT_ROLE, "roleId");
		TenantPermissionAuthorizationManager manager = manager(route);
		MockHttpServletRequest request = request(route.path().replace("{roleId}", ROLE_ID.toString()));
		request.setAttribute(TenantContextFilter.TENANT_CONTEXT_ATTRIBUTE,
				new TenantContext(TENANT_ID, "Asia/Jakarta"));
		when(assignmentRepository.existsActivePermission(
				ACCOUNT_ID, TENANT_ID, "tenant:roles:read")).thenReturn(true);
		when(roleRepository.existsActiveRoleInTenant(ROLE_ID, TENANT_ID)).thenReturn(true);

		AuthorizationDecision allowed = manager.authorize(
				() -> UsernamePasswordAuthenticationToken.authenticated(
						ACCOUNT_ID.toString(), null, java.util.List.of()),
				new RequestAuthorizationContext(request, Map.of()));

		assertTrue(allowed.isGranted());
		verify(assignmentRepository).existsActivePermission(
				ACCOUNT_ID, TENANT_ID, "tenant:roles:read");
		verify(roleRepository).existsActiveRoleInTenant(ROLE_ID, TENANT_ID);
	}

	@Test
	void deniesMissingPermissionOrCrossTenantResource() throws Exception {
		PermissionRoute route = new PermissionRoute(
				"GET", "/api/v1/tenant/roles/{roleId}", "tenant:roles:read",
				ResourceType.TENANT_ROLE, "roleId");
		TenantPermissionAuthorizationManager manager = manager(route);
		MockHttpServletRequest request = request(route.path().replace("{roleId}", ROLE_ID.toString()));
		request.setAttribute(TenantContextFilter.TENANT_CONTEXT_ATTRIBUTE,
				new TenantContext(TENANT_ID, "Asia/Jakarta"));
		when(assignmentRepository.existsActivePermission(
				ACCOUNT_ID, TENANT_ID, "tenant:roles:read")).thenReturn(true);
		when(roleRepository.existsActiveRoleInTenant(ROLE_ID, TENANT_ID)).thenReturn(false);

		AuthorizationDecision denied = manager.authorize(
				() -> UsernamePasswordAuthenticationToken.authenticated(
						ACCOUNT_ID.toString(), null, java.util.List.of()),
				new RequestAuthorizationContext(request, Map.of()));

		assertFalse(denied.isGranted());
	}

	@Test
	void failsClosedAndMarksAuthorizationBackendFailure() throws Exception {
		PermissionRoute route = new PermissionRoute(
				"GET", "/api/v1/tenant/roles", "tenant:roles:read", null, null);
		TenantPermissionAuthorizationManager manager = manager(route);
		MockHttpServletRequest request = request(route.path());
		request.setAttribute(TenantContextFilter.TENANT_CONTEXT_ATTRIBUTE,
				new TenantContext(TENANT_ID, "Asia/Jakarta"));
		when(assignmentRepository.existsActivePermission(
				ACCOUNT_ID, TENANT_ID, "tenant:roles:read"))
				.thenThrow(new DataAccessResourceFailureException("database unavailable"));

		AuthorizationDecision denied = manager.authorize(
				() -> UsernamePasswordAuthenticationToken.authenticated(
						ACCOUNT_ID.toString(), null, java.util.List.of()),
				new RequestAuthorizationContext(request, Map.of()));

		assertFalse(denied.isGranted());
		assertTrue(Boolean.TRUE.equals(request.getAttribute(
				TenantPermissionAuthorizationManager.BACKEND_FAILURE_ATTRIBUTE)));
	}

	private TenantPermissionAuthorizationManager manager(PermissionRoute route) {
		return new TenantPermissionAuthorizationManager(
				assignmentRepository, roleRepository, membershipRepository, route);
	}

	private static MockHttpServletRequest request(String path) {
		MockHttpServletRequest request = new MockHttpServletRequest();
		request.setMethod("GET");
		request.setRequestURI(path);
		return request;
	}
}
