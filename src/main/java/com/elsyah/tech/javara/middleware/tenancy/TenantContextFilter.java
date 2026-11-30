package com.elsyah.tech.javara.middleware.tenancy;

import java.io.IOException;
import java.util.Enumeration;
import java.util.List;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpStatus;
import org.springframework.web.filter.OncePerRequestFilter;

import com.elsyah.tech.javara.response.common.ApiResponse;

import tools.jackson.databind.ObjectMapper;

/**
 * TenantContextFilter is a filter for resolving and setting the tenant context for each request.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-30
 * @contact: https://www.linkedin.com/in/elmansyah
 */
public class TenantContextFilter extends OncePerRequestFilter {
    public static final String TENANT_HEADER = "X-Tenant-Key";

    private final TenantResolver tenantResolver;
    private final TenancyProperties properties;
    private final ObjectMapper objectMapper;

    public TenantContextFilter(
            TenantResolver tenantResolver,
            TenancyProperties properties,
            ObjectMapper objectMapper) {
        this.tenantResolver = tenantResolver;
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        try {
            TenantContextHolder.TenantContext context = resolveContext(request);
            TenantContextHolder.set(context);
            filterChain.doFilter(request, response);
        } catch (TenantContextException exception) {
            writeFailure(response, exception.status(), exception.getMessage());
        } finally {
            TenantContextHolder.clear();
        }
    }

    private TenantContextHolder.TenantContext resolveContext(HttpServletRequest request) {
        if (properties.mode() == TenancyMode.SINGLE) {
            return requireTenant("default");
        }

        String path = requestPath(request);
        if (path.equals("/api/v1/auth/invitations/accept")
                || path.equals("/api/v1/external/invitations/accept")) {
            return null;
        }

        List<String> values = headerValues(request);
        if (values.size() > 1 || values.stream().anyMatch(String::isBlank)) {
            throw new TenantContextException(
                    HttpStatus.BAD_REQUEST, "Exactly one non-empty X-Tenant-Key is allowed");
        }
        if (values.isEmpty()) {
            if (request.getMethod().equalsIgnoreCase("OPTIONS")) {
                return null;
            }
            if (requestPath(request).startsWith("/api/")) {
                throw new TenantContextException(
                        HttpStatus.BAD_REQUEST, "X-Tenant-Key is required for API requests");
            }
            return null;
        }

        String tenantKey = values.getFirst();
        if (!tenantKey.matches("[a-z0-9][a-z0-9_-]{0,63}")) {
            throw new TenantContextException(HttpStatus.BAD_REQUEST, "Invalid tenant key");
        }
        return requireTenant(tenantKey);
    }

    private TenantContextHolder.TenantContext requireTenant(String tenantKey) {
        TenantContextHolder.TenantContext tenant =
                tenantResolver.resolveActiveTenant(tenantKey);
        if (tenant == null) {
            throw new TenantContextException(HttpStatus.NOT_FOUND, "Tenant not found");
        }
        return tenant;
    }

    private static List<String> headerValues(HttpServletRequest request) {
        Enumeration<String> headers = request.getHeaders(TENANT_HEADER);
        return headers == null ? List.of() : java.util.Collections.list(headers);
    }

    private static String requestPath(HttpServletRequest request) {
        String path = request.getRequestURI();
        String contextPath = request.getContextPath();
        return contextPath.isEmpty() || !path.startsWith(contextPath)
                ? path
                : path.substring(contextPath.length());
    }

    private void writeFailure(
            HttpServletResponse response, HttpStatus status, String message) throws IOException {
        response.setStatus(status.value());
        response.setContentType("application/json");
        objectMapper.writeValue(response.getOutputStream(), ApiResponse.failure(status, message));
    }

    private static final class TenantContextException extends RuntimeException {
        private final HttpStatus status;

        private TenantContextException(HttpStatus status, String message) {
            super(message);
            this.status = status;
        }

        private HttpStatus status() {
            return status;
        }
    }
}
