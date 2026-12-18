package com.elsyah.tech.javara.core.filter;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.http.server.PathContainer;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;

import com.elsyah.tech.javara.core.config.TenantContextProperties;
import com.elsyah.tech.javara.core.entity.installation.InstallationSettingEntity;
import com.elsyah.tech.javara.core.entity.tenancy.TenantEntity;
import com.elsyah.tech.javara.core.repository.installation.InstallationSettingRepository;
import com.elsyah.tech.javara.core.repository.tenancy.TenantMembershipRepository;
import com.elsyah.tech.javara.core.repository.tenancy.TenantRepository;
import com.elsyah.tech.javara.core.response.ApiResponse;

import tools.jackson.databind.ObjectMapper;

public final class TenantContextFilter extends OncePerRequestFilter {
	public static final String TENANT_CONTEXT_ATTRIBUTE =
			TenantContextFilter.class.getName() + ".tenantContext";
	public static final String MDC_KEY = "tenantId";

	private final InstallationSettingRepository installationSettingRepository;
	private final TenantRepository tenantRepository;
	private final TenantMembershipRepository tenantMembershipRepository;
	private final ObjectMapper objectMapper;
	private final List<PathPattern> tenantScopedPaths;

	public TenantContextFilter(
			InstallationSettingRepository installationSettingRepository,
			TenantRepository tenantRepository,
			TenantMembershipRepository tenantMembershipRepository,
			ObjectMapper objectMapper,
			TenantContextProperties properties) {
		this.installationSettingRepository = installationSettingRepository;
		this.tenantRepository = tenantRepository;
		this.tenantMembershipRepository = tenantMembershipRepository;
		this.objectMapper = objectMapper;
		this.tenantScopedPaths = properties.tenantScopedPaths().stream()
				.map(PathPatternParser.defaultInstance::parse)
				.toList();
	}

	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		boolean dispatchWithSavedContext =
				request.getDispatcherType() != jakarta.servlet.DispatcherType.REQUEST
						&& getTenantContext(request) != null;
		return !dispatchWithSavedContext
				&& (tenantScopedPaths.isEmpty() || !matchesTenantScopedPath(request));
	}

	@Override
	protected boolean shouldNotFilterAsyncDispatch() {
		return false;
	}

	@Override
	protected boolean shouldNotFilterErrorDispatch() {
		return false;
	}

	@Override
	protected void doFilterInternal(
			HttpServletRequest request,
			HttpServletResponse response,
			FilterChain filterChain) throws ServletException, IOException {
		TenantContext existingContext = getTenantContext(request);
		if (request.getDispatcherType() != jakarta.servlet.DispatcherType.REQUEST) {
			continueWithContext(existingContext, request, response, filterChain);
			return;
		}

		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication == null || !authentication.isAuthenticated()
				|| authentication instanceof AnonymousAuthenticationToken) {
			filterChain.doFilter(request, response);
			return;
		}
		UUID accountId = parseAccountId(authentication.getName());
		if (accountId == null) {
			writeFailure(response, HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED");
			return;
		}

		String tenantKey = request.getHeader("X-Tenant-Key");
		Resolution resolution;
		try {
			resolution = resolveTenant(tenantKey, accountId);
		} catch (DataAccessException exception) {
			writeFailure(response, HttpStatus.SERVICE_UNAVAILABLE, "TENANT_RESOLUTION_UNAVAILABLE");
			return;
		}
		if (resolution.failureStatus() != null) {
			writeFailure(response, resolution.failureStatus(), resolution.failureCode());
			return;
		}
		continueWithContext(resolution.context(), request, response, filterChain);
	}

	@Override
	protected void doFilterNestedErrorDispatch(
			HttpServletRequest request,
			HttpServletResponse response,
			FilterChain filterChain) throws ServletException, IOException {
		continueWithContext(getTenantContext(request), request, response, filterChain);
	}

	private boolean matchesTenantScopedPath(HttpServletRequest request) {
		String path = request.getRequestURI().substring(request.getContextPath().length());
		PathContainer pathContainer = PathContainer.parsePath(path);
		return tenantScopedPaths.stream().anyMatch(pattern -> pattern.matches(pathContainer));
	}

	private void continueWithContext(
			TenantContext context,
			HttpServletRequest request,
			HttpServletResponse response,
			FilterChain filterChain) throws ServletException, IOException {
		if (context == null) {
			filterChain.doFilter(request, response);
			return;
		}
		request.setAttribute(TENANT_CONTEXT_ATTRIBUTE, context);
		String previous = MDC.get(MDC_KEY);
		MDC.put(MDC_KEY, context.tenantId().toString());
		try {
			filterChain.doFilter(request, response);
		} finally {
			if (previous == null) {
				MDC.remove(MDC_KEY);
			} else {
				MDC.put(MDC_KEY, previous);
			}
		}
	}

	private static TenantContext getTenantContext(HttpServletRequest request) {
		Object context = request.getAttribute(TENANT_CONTEXT_ATTRIBUTE);
		return context instanceof TenantContext tenantContext ? tenantContext : null;
	}

	private Resolution resolveTenant(String tenantKey, UUID accountId) {
		InstallationSettingEntity setting = installationSettingRepository
				.findById(InstallationSettingEntity.SINGLETON_ID).orElse(null);
		if (setting == null) {
			return Resolution.failure(HttpStatus.SERVICE_UNAVAILABLE, "TENANCY_NOT_INITIALIZED");
		}

		if (setting.getTenancyMode() == InstallationSettingEntity.TenancyMode.SINGLE) {
			if (tenantKey != null) {
				return Resolution.failure(HttpStatus.BAD_REQUEST, "TENANT_HEADER_NOT_ALLOWED");
			}
			List<TenantEntity> activeTenants =
					tenantRepository.findAllByStatus(TenantEntity.Status.ACTIVE);
			if (activeTenants.size() != 1) {
				return Resolution.failure(
						HttpStatus.SERVICE_UNAVAILABLE, "TENANCY_CONFIGURATION_INVALID");
			}
			return resolveMembership(activeTenants.getFirst(), accountId);
		}

		if (tenantKey == null || tenantKey.isBlank()) {
			return Resolution.failure(HttpStatus.BAD_REQUEST, "TENANT_CONTEXT_REQUIRED");
		}
		TenantEntity tenant = tenantRepository
				.findByTenantKeyAndStatus(tenantKey, TenantEntity.Status.ACTIVE)
				.orElse(null);
		if (tenant == null) {
			return Resolution.failure(HttpStatus.NOT_FOUND, "TENANT_NOT_FOUND");
		}
		return resolveMembership(tenant, accountId);
	}

	private Resolution resolveMembership(TenantEntity tenant, UUID accountId) {
		if (!tenantMembershipRepository.existsActiveMembership(accountId, tenant.getTenantId())) {
			return Resolution.failure(HttpStatus.NOT_FOUND, "TENANT_NOT_FOUND");
		}
		return Resolution.success(context(tenant));
	}

	private static TenantContext context(TenantEntity tenant) {
		return new TenantContext(tenant.getTenantId(), tenant.getTimeZone());
	}

	private static UUID parseAccountId(String value) {
		try {
			return value == null ? null : UUID.fromString(value);
		} catch (IllegalArgumentException exception) {
			return null;
		}
	}

	private void writeFailure(HttpServletResponse response, HttpStatus status, String code)
			throws IOException {
		response.setStatus(status.value());
		response.setContentType("application/json");
		response.setCharacterEncoding("UTF-8");
		objectMapper.writeValue(response.getOutputStream(), ApiResponse.failure(status, code));
	}

	private record Resolution(TenantContext context, HttpStatus failureStatus, String failureCode) {
		private static Resolution success(TenantContext context) {
			return new Resolution(context, null, null);
		}

		private static Resolution failure(HttpStatus status, String code) {
			return new Resolution(null, status, code);
		}
	}
}
