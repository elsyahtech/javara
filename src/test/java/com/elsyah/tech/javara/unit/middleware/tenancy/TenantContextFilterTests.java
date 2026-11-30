package com.elsyah.tech.javara.unit.middleware.tenancy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import com.elsyah.tech.javara.middleware.tenancy.TenantContextFilter;
import com.elsyah.tech.javara.middleware.tenancy.TenantContextHolder;
import com.elsyah.tech.javara.middleware.tenancy.TenantResolver;
import com.elsyah.tech.javara.middleware.tenancy.TenancyMode;
import com.elsyah.tech.javara.middleware.tenancy.TenancyProperties;

import tools.jackson.databind.ObjectMapper;

class TenantContextFilterTests {
    private final TenantResolver tenantResolver = mock(TenantResolver.class);

    @AfterEach
    void clearTenantContext() {
        TenantContextHolder.clear();
    }

    @Test
    void bindsResolvedActiveTenantForRequestAndClearsItAfterward() throws Exception {
        UUID tenantId = UUID.randomUUID();
        when(tenantResolver.resolveActiveTenant("acme"))
                .thenReturn(new TenantContextHolder.TenantContext(tenantId, "acme"));
        TenantContextFilter filter = new TenantContextFilter(
                tenantResolver,
                new TenancyProperties(TenancyMode.SHARED),
                new ObjectMapper());
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(TenantContextFilter.TENANT_HEADER, "acme");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<TenantContextHolder.TenantContext> observedContext = new AtomicReference<>();

        filter.doFilter(request, response, (incomingRequest, outgoingResponse) ->
                observedContext.set(TenantContextHolder.current().orElseThrow()));

        assertEquals(tenantId, observedContext.get().tenantId());
        assertFalse(TenantContextHolder.current().isPresent());
        verify(tenantResolver).resolveActiveTenant("acme");
    }

    @Test
    void rejectsUnknownTenantBeforeCallingTheFilterChain() throws Exception {
        TenantContextFilter filter = new TenantContextFilter(
                tenantResolver,
                new TenancyProperties(TenancyMode.SHARED),
                new ObjectMapper());
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(TenantContextFilter.TENANT_HEADER, "unknown");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, (incomingRequest, outgoingResponse) -> {
            throw new AssertionError("Filter chain must not run for an unknown tenant");
        });

        assertEquals(404, response.getStatus());
        assertFalse(TenantContextHolder.current().isPresent());
    }

    @Test
    void rejectsApiRequestWithoutTenantHeader() throws Exception {
        TenantContextFilter filter = new TenantContextFilter(
                tenantResolver,
                new TenancyProperties(TenancyMode.SHARED),
                new ObjectMapper());
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI("/api/v1/users");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, (incomingRequest, outgoingResponse) -> {
            throw new AssertionError("API request without tenant must be rejected");
        });

        assertEquals(400, response.getStatus());
        assertFalse(TenantContextHolder.current().isPresent());
    }

    @Test
    void allowsInvitationAcceptanceWithoutTenantHeaderBecauseTokenSelectsTenant() throws Exception {
        TenantContextFilter filter = new TenantContextFilter(
                tenantResolver,
                new TenancyProperties(TenancyMode.SHARED),
                new ObjectMapper());
        MockHttpServletRequest request = new MockHttpServletRequest(
                "POST", "/api/v1/auth/invitations/accept");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<TenantContextHolder.TenantContext> observedContext = new AtomicReference<>();

        filter.doFilter(request, response, (incomingRequest, outgoingResponse) ->
                observedContext.set(TenantContextHolder.current().orElse(null)));

        assertNull(observedContext.get());
        assertEquals(200, response.getStatus());
    }

    @Test
    void allowsExternalInvitationAcceptanceWithoutTenantHeader() throws Exception {
        TenantContextFilter filter = new TenantContextFilter(
                tenantResolver,
                new TenancyProperties(TenancyMode.SHARED),
                new ObjectMapper());
        MockHttpServletRequest request = new MockHttpServletRequest(
                "POST", "/api/v1/external/invitations/accept");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<TenantContextHolder.TenantContext> observedContext = new AtomicReference<>();

        filter.doFilter(request, response, (incomingRequest, outgoingResponse) ->
                observedContext.set(TenantContextHolder.current().orElse(null)));

        assertNull(observedContext.get());
        assertEquals(200, response.getStatus());
    }

    @Test
    void allowsNonApiRequestWithoutTenantHeader() throws Exception {
        TenantContextFilter filter = new TenantContextFilter(
                tenantResolver,
                new TenancyProperties(TenancyMode.SHARED),
                new ObjectMapper());
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI("/actuator/health");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<TenantContextHolder.TenantContext> observedContext = new AtomicReference<>();

        filter.doFilter(request, response, (incomingRequest, outgoingResponse) ->
                observedContext.set(TenantContextHolder.current().orElse(null)));

        assertNull(observedContext.get());
    }

    @Test
    void allowsCorsPreflightWithoutTenantHeader() throws Exception {
        TenantContextFilter filter = new TenantContextFilter(
                tenantResolver,
                new TenancyProperties(TenancyMode.SHARED),
                new ObjectMapper());
        MockHttpServletRequest request = new MockHttpServletRequest("OPTIONS", "/api/v1/users");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, (incomingRequest, outgoingResponse) -> {});

        assertEquals(200, response.getStatus());
    }
}
