package com.elsyah.tech.javara.unit.middleware.tenancy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.ServletException;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import com.elsyah.tech.javara.exception.ApiException;
import com.elsyah.tech.javara.middleware.tenancy.TenantContextFilter;
import com.elsyah.tech.javara.middleware.tenancy.TenantContextHolder;
import com.elsyah.tech.javara.middleware.tenancy.TenantResolver;
import com.elsyah.tech.javara.middleware.tenancy.TenantScopeService;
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
    void isolatesConcurrentTenantRequestsAndClearsEachWorkerContext() throws Exception {
        var tenantA = new TenantContextHolder.TenantContext(UUID.randomUUID(), "tenant-a");
        var tenantB = new TenantContextHolder.TenantContext(UUID.randomUUID(), "tenant-b");
        when(tenantResolver.resolveActiveTenant("tenant-a")).thenReturn(tenantA);
        when(tenantResolver.resolveActiveTenant("tenant-b")).thenReturn(tenantB);
        TenantContextFilter filter = new TenantContextFilter(
                tenantResolver,
                new TenancyProperties(TenancyMode.SHARED),
                new ObjectMapper());
        CountDownLatch requestsEntered = new CountDownLatch(2);
        CountDownLatch continueRequests = new CountDownLatch(1);
        var executor = Executors.newFixedThreadPool(2);

        try {
            var first = executor.submit(() -> observeTenantDuringRequest(
                    filter, "tenant-a", requestsEntered, continueRequests));
            var second = executor.submit(() -> observeTenantDuringRequest(
                    filter, "tenant-b", requestsEntered, continueRequests));

            assertTrue(requestsEntered.await(5, TimeUnit.SECONDS));
            continueRequests.countDown();

            assertEquals(new FilterObservation(tenantA, null), first.get(5, TimeUnit.SECONDS));
            assertEquals(new FilterObservation(tenantB, null), second.get(5, TimeUnit.SECONDS));
        } finally {
            continueRequests.countDown();
            executor.shutdownNow();
        }
    }

    @Test
    void doesNotBindTenantOnAsyncServletDispatchAndTenantAccessFailsClosed() throws Exception {
        TenantContextFilter filter = new TenantContextFilter(
                tenantResolver,
                new TenancyProperties(TenancyMode.SHARED),
                new ObjectMapper());
        TenantScopeService tenantScopeService = new TenantScopeService(
                mock(JdbcTemplate.class), new TenancyProperties(TenancyMode.SHARED));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setDispatcherType(DispatcherType.ASYNC);
        request.setRequestURI("/api/v1/users");
        request.addHeader(TenantContextFilter.TENANT_HEADER, "acme");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, (incomingRequest, outgoingResponse) -> {
            assertFalse(TenantContextHolder.current().isPresent());
            ApiException exception = assertThrows(
                    ApiException.class, tenantScopeService::requireTenantId);
            assertEquals(HttpStatus.BAD_REQUEST, exception.getHttpStatus());
        });

        verify(tenantResolver, never()).resolveActiveTenant("acme");
        assertFalse(TenantContextHolder.current().isPresent());
    }

    @Test
    void executorTaskAfterRequestDoesNotInheritTenantAndFailsClosed() throws Exception {
        var tenant = new TenantContextHolder.TenantContext(UUID.randomUUID(), "acme");
        when(tenantResolver.resolveActiveTenant("acme")).thenReturn(tenant);
        TenantContextFilter filter = new TenantContextFilter(
                tenantResolver,
                new TenancyProperties(TenancyMode.SHARED),
                new ObjectMapper());
        TenantScopeService tenantScopeService = new TenantScopeService(
                mock(JdbcTemplate.class), new TenancyProperties(TenancyMode.SHARED));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(TenantContextFilter.TENANT_HEADER, "acme");
        MockHttpServletResponse response = new MockHttpServletResponse();
        CountDownLatch requestFinished = new CountDownLatch(1);
        AtomicReference<Future<UUID>> tenantLookup = new AtomicReference<>();
        var executor = Executors.newSingleThreadExecutor();

        try {
            filter.doFilter(request, response, (incomingRequest, outgoingResponse) -> {
                assertEquals(tenant, TenantContextHolder.current().orElseThrow());
                tenantLookup.set(executor.submit(() -> {
                    if (!requestFinished.await(5, TimeUnit.SECONDS)) {
                        throw new AssertionError("Request did not finish before executor task");
                    }
                    assertFalse(TenantContextHolder.current().isPresent());
                    return tenantScopeService.requireTenantId();
                }));
            });

            assertFalse(TenantContextHolder.current().isPresent());
            requestFinished.countDown();

            ExecutionException exception = assertThrows(
                    ExecutionException.class,
                    () -> tenantLookup.get().get(5, TimeUnit.SECONDS));
            ApiException apiException =
                    assertInstanceOf(ApiException.class, exception.getCause());
            assertEquals(HttpStatus.BAD_REQUEST, apiException.getHttpStatus());
        } finally {
            requestFinished.countDown();
            executor.shutdownNow();
        }
    }

    private static FilterObservation observeTenantDuringRequest(
            TenantContextFilter filter,
            String tenantKey,
            CountDownLatch requestsEntered,
            CountDownLatch continueRequests) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(TenantContextFilter.TENANT_HEADER, tenantKey);
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<TenantContextHolder.TenantContext> observedContext = new AtomicReference<>();

        filter.doFilter(request, response, (incomingRequest, outgoingResponse) -> {
            observedContext.set(TenantContextHolder.current().orElseThrow());
            requestsEntered.countDown();
            try {
                if (!continueRequests.await(5, TimeUnit.SECONDS)) {
                    throw new AssertionError("Concurrent tenant requests were not released");
                }
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                throw new ServletException("Concurrent tenant request was interrupted", exception);
            }
        });

        return new FilterObservation(
                observedContext.get(),
                TenantContextHolder.current().orElse(null));
    }

    private record FilterObservation(
            TenantContextHolder.TenantContext duringRequest,
            TenantContextHolder.TenantContext afterRequest) {}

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
