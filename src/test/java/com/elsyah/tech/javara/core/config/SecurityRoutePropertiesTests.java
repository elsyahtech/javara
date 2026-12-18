package com.elsyah.tech.javara.core.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.elsyah.tech.javara.core.config.SecurityRouteProperties;
import com.elsyah.tech.javara.core.config.SecurityRouteProperties.PermissionRoute;
import com.elsyah.tech.javara.core.config.SecurityRouteProperties.ResourceType;

class SecurityRoutePropertiesTests {

	@Test
	void acceptsExactPublicPathsAndExplicitProtectedPatterns() {
		assertDoesNotThrow(() ->
				new SecurityRouteProperties(List.of("/api/v1/account/login"), List.of("/api/v1/admin/**")));
	}

	@Test
	void rejectsBroadPublicPatternsAndProtectedPatternsThatIncludePublicPaths() {
		assertThrows(IllegalArgumentException.class,
				() -> new SecurityRouteProperties(List.of("/api/v1/**"), List.of()));
		assertThrows(IllegalArgumentException.class,
				() -> new SecurityRouteProperties(
						List.of("/api/v1/account/login"), List.of("/api/v1/**")));
	}

	@Test
	void permissionRouteMustBeAuthenticatedAndMayScopePathResource() {
		assertDoesNotThrow(() -> new SecurityRouteProperties(
				List.of(),
				List.of("/api/v1/tenant/roles/{roleId}"),
				List.of(new PermissionRoute(
						"GET", "/api/v1/tenant/roles/{roleId}", "tenant:roles:read",
						ResourceType.TENANT_ROLE, "roleId"))));

		assertThrows(IllegalArgumentException.class, () -> new SecurityRouteProperties(
				List.of(),
				List.of(),
				List.of(new PermissionRoute(
						"GET", "/api/v1/tenant/roles", "tenant:roles:read", null, null))));
	}

	@Test
	void rejectsWildcardOrMalformedPermissionKeys() {
		assertThrows(IllegalArgumentException.class, () -> new SecurityRouteProperties(
				List.of(),
				List.of("/api/v1/tenant/roles"),
				List.of(new PermissionRoute(
						"GET", "/api/v1/tenant/roles", "tenant:roles:*", null, null))));
	}
}
