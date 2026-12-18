package com.elsyah.tech.javara.core.config;

import java.util.HashSet;
import java.util.List;

import org.springframework.http.HttpMethod;
import org.springframework.http.server.PathContainer;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.ConstructorBinding;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.util.pattern.PathPatternParser;

@Validated
@ConfigurationProperties("app.security.routes")
public record SecurityRouteProperties(
		List<String> publicPaths,
		List<String> authenticatedPaths,
		List<PermissionRoute> permissionRoutes) {
	@ConstructorBinding
	public SecurityRouteProperties {
		publicPaths = publicPaths == null ? List.of() : List.copyOf(publicPaths);
		authenticatedPaths = authenticatedPaths == null ? List.of() : List.copyOf(authenticatedPaths);
		permissionRoutes = permissionRoutes == null ? List.of() : List.copyOf(permissionRoutes);
		validate(publicPaths, authenticatedPaths, permissionRoutes);
	}

	public SecurityRouteProperties(List<String> publicPaths, List<String> authenticatedPaths) {
		this(publicPaths, authenticatedPaths, List.of());
	}

	private static void validate(
			List<String> publicPaths,
			List<String> authenticatedPaths,
			List<PermissionRoute> permissionRoutes) {
		HashSet<String> combined = new HashSet<>();
		for (String path : publicPaths) {
			validatePath(path);
			if (path.contains("*") || path.contains("{") || path.contains("}")) {
				throw new IllegalArgumentException("Public route entries must be exact paths, not patterns");
			}
			if (!combined.add(path)) {
				throw new IllegalArgumentException("Security route patterns must not be duplicated");
			}
		}
		for (String path : authenticatedPaths) {
			validatePath(path);
			if (!combined.add(path)) {
				throw new IllegalArgumentException(
						"Security route patterns must not overlap between public and authenticated lists");
			}
			if (publicPaths.stream().anyMatch(publicPath ->
					org.springframework.web.util.pattern.PathPatternParser.defaultInstance
							.parse(path).matches(PathContainer.parsePath(publicPath)))) {
				throw new IllegalArgumentException(
						"Authenticated route patterns must not include a public route");
			}
		}
		HashSet<String> permissionRouteKeys = new HashSet<>();
		for (PermissionRoute route : permissionRoutes) {
			route.validate();
			if (!authenticatedPaths.contains(route.path())) {
				throw new IllegalArgumentException(
						"Permission routes must also be listed in authenticated-paths");
			}
			if (publicPaths.contains(route.path())) {
				throw new IllegalArgumentException("Permission routes must not be public");
			}
			if (!permissionRouteKeys.add(route.method() + " " + route.path())) {
				throw new IllegalArgumentException("Permission route method and path must be unique");
			}
		}
	}

	private static void validatePath(String path) {
		if (path == null || !path.startsWith("/") || path.contains("//")) {
			throw new IllegalArgumentException("Security route paths must be absolute application paths");
		}
		PathPatternParser.defaultInstance.parse(path);
	}

	public record PermissionRoute(
			String method,
			String path,
			String permission,
			ResourceType resourceType,
			String resourceIdVariable) {
		private void validate() {
			if (method == null || !method.matches("[A-Z]{3,10}")) {
				throw new IllegalArgumentException("Permission route method must be an uppercase HTTP method");
			}
			try {
				HttpMethod.valueOf(method);
			} catch (IllegalArgumentException exception) {
				throw new IllegalArgumentException(
						"Permission route method is not a supported HTTP method", exception);
			}
			validatePath(path);
			if (permission == null || !permission.matches("[a-z0-9_-]+(?::[a-z0-9_-]+){2,}")) {
				throw new IllegalArgumentException(
						"Permission route key must be a lowercase exact permission key");
			}
			if ((resourceType == null) != (resourceIdVariable == null)) {
				throw new IllegalArgumentException(
						"Resource type and resource id variable must be configured together");
			}
			if (resourceIdVariable != null) {
				if (!resourceIdVariable.matches("[A-Za-z][A-Za-z0-9]*")) {
					throw new IllegalArgumentException(
							"Resource id variable must be a safe path variable name");
				}
				if (!path.contains("{" + resourceIdVariable + "}")) {
					throw new IllegalArgumentException(
							"Resource id variable must be present in the permission route path");
				}
			}
		}
	}

	public enum ResourceType {
		TENANT_ROLE,
		TENANT_MEMBERSHIP
	}
}
