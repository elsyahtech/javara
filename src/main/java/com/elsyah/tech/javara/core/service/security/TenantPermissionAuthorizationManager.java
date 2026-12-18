package com.elsyah.tech.javara.core.service.security;

import java.util.UUID;
import java.util.function.Supplier;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.dao.DataAccessException;
import org.springframework.http.server.PathContainer;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;

import com.elsyah.tech.javara.core.config.SecurityRouteProperties.PermissionRoute;
import com.elsyah.tech.javara.core.config.SecurityRouteProperties.ResourceType;
import com.elsyah.tech.javara.core.filter.TenantContext;
import com.elsyah.tech.javara.core.filter.TenantContextFilter;
import com.elsyah.tech.javara.core.repository.authorization.MembershipRoleAssignmentRepository;
import com.elsyah.tech.javara.core.repository.authorization.TenantRoleRepository;
import com.elsyah.tech.javara.core.repository.tenancy.TenantMembershipRepository;

public final class TenantPermissionAuthorizationManager
		implements AuthorizationManager<RequestAuthorizationContext> {
	public static final String BACKEND_FAILURE_ATTRIBUTE =
			TenantPermissionAuthorizationManager.class.getName() + ".backendFailure";

	private final MembershipRoleAssignmentRepository assignmentRepository;
	private final TenantRoleRepository roleRepository;
	private final TenantMembershipRepository membershipRepository;
	private final PermissionRoute route;
	private final PathPattern pathPattern;

	public TenantPermissionAuthorizationManager(
			MembershipRoleAssignmentRepository assignmentRepository,
			TenantRoleRepository roleRepository,
			TenantMembershipRepository membershipRepository,
			PermissionRoute route) {
		this.assignmentRepository = assignmentRepository;
		this.roleRepository = roleRepository;
		this.membershipRepository = membershipRepository;
		this.route = route;
		this.pathPattern = PathPatternParser.defaultInstance.parse(route.path());
	}

	@Override
	public AuthorizationDecision authorize(
			Supplier<? extends Authentication> authentication,
			RequestAuthorizationContext context) {
		HttpServletRequest request = context.getRequest();
		Authentication principal = authentication.get();
		UUID accountId = principal == null ? null : parseUuid(principal.getName());
		Object tenantAttribute = request.getAttribute(TenantContextFilter.TENANT_CONTEXT_ATTRIBUTE);
		TenantContext tenantContext = tenantAttribute instanceof TenantContext value ? value : null;
		if (accountId == null || tenantContext == null) {
			return new AuthorizationDecision(false);
		}

		try {
			if (!assignmentRepository.existsActivePermission(
					accountId, tenantContext.tenantId(), route.permission())) {
				return new AuthorizationDecision(false);
			}
			if (route.resourceType() == null) {
				return new AuthorizationDecision(true);
			}
			UUID resourceId = resourceId(request);
			return new AuthorizationDecision(resourceId != null
					&& belongsToTenant(route.resourceType(), resourceId, tenantContext.tenantId()));
		} catch (DataAccessException exception) {
			request.setAttribute(BACKEND_FAILURE_ATTRIBUTE, true);
			return new AuthorizationDecision(false);
		}
	}

	private UUID resourceId(HttpServletRequest request) {
		String requestPath = request.getRequestURI().substring(request.getContextPath().length());
		PathPattern.PathMatchInfo match = pathPattern.matchAndExtract(PathContainer.parsePath(requestPath));
		if (match == null) {
			return null;
		}
		return parseUuid(match.getUriVariables().get(route.resourceIdVariable()));
	}

	private boolean belongsToTenant(ResourceType resourceType, UUID resourceId, UUID tenantId) {
		return switch (resourceType) {
			case TENANT_ROLE -> roleRepository.existsActiveRoleInTenant(resourceId, tenantId);
			case TENANT_MEMBERSHIP -> membershipRepository.existsActiveMembershipResourceInTenant(
					resourceId, tenantId,
					com.elsyah.tech.javara.core.entity.tenancy.TenantMembershipEntity.Status.ACTIVE);
		};
	}

	private static UUID parseUuid(String value) {
		try {
			return value == null ? null : UUID.fromString(value);
		} catch (IllegalArgumentException exception) {
			return null;
		}
	}
}
