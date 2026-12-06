package com.elsyah.tech.javara.unit.auth.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import com.elsyah.tech.javara.controller.auth.ServiceClientController;
import com.elsyah.tech.javara.response.auth.ServiceClientSummaryResponse;
import com.elsyah.tech.javara.request.auth.UpdateServiceClientRequest;
import com.elsyah.tech.javara.service.auth.ServiceClientService;

@SpringJUnitConfig(ServiceClientControllerAuthorizationTests.TestConfiguration.class)
class ServiceClientControllerAuthorizationTests {
    @Autowired
    private ServiceClientController controller;

    @Autowired
    private ServiceClientService service;

    @BeforeEach
    void clearPriorAuthenticationAndInvocations() {
        SecurityContextHolder.clearContext();
        clearInvocations(service);
    }

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void serviceClientManagerCanReadPaginatedClientSummaries() {
        authenticate("service-clients:manage");
        var pageable = PageRequest.of(0, 20);
        var client = new ServiceClientSummaryResponse(
                "svc_example", "inventory sync", Set.of("service.read"), Instant.EPOCH, "ACTIVE");
        when(service.findAll(pageable)).thenReturn(new PageImpl<>(List.of(client), pageable, 1));

        var response = controller.findAll(0, 20);

        assertThat(response.getBody().getData()).containsExactly(client);
        assertThat(response.getBody().getAdditionalFields())
                .containsEntry("page", 0)
                .containsEntry("size", 20)
                .containsEntry("count", 1)
                .containsEntry("totalElements", 1L);
        verify(service).findAll(pageable);
    }

    @Test
    void standardUserCannotReadServiceClientSummaries() {
        authenticate("users:read");

        assertThatThrownBy(() -> controller.findAll(0, 20))
                .isInstanceOf(AccessDeniedException.class);

        verifyNoInteractions(service);
    }

    @Test
    void serviceClientManagerCanUpdateClientMetadata() {
        authenticate("service-clients:manage");
        var request = new UpdateServiceClientRequest("updated inventory sync", Set.of("service.write"));
        var responseSummary = new ServiceClientSummaryResponse(
                "svc_example", "updated inventory sync", Set.of("service.write"), Instant.EPOCH, "ACTIVE");
        when(service.update("svc_example", request)).thenReturn(responseSummary);

        var response = controller.update("svc_example", request);

        assertThat(response.getData()).isEqualTo(responseSummary);
        verify(service).update("svc_example", request);
    }

    @Test
    void standardUserCannotUpdateServiceClientMetadata() {
        authenticate("users:read");

        assertThatThrownBy(() -> controller.update(
                "svc_example",
                new UpdateServiceClientRequest("updated inventory sync", Set.of("service.write"))))
                .isInstanceOf(AccessDeniedException.class);

        verifyNoInteractions(service);
    }

    @Test
    void invalidPaginationIsRejectedWithoutCallingService() {
        authenticate("service-clients:manage");

        assertThat(controller.findAll(-1, 20).getStatusCode().value()).isEqualTo(400);
        assertThat(controller.findAll(0, 0).getStatusCode().value()).isEqualTo(400);
        assertThat(controller.findAll(0, 101).getStatusCode().value()).isEqualTo(400);

        verifyNoInteractions(service);
    }

    private static void authenticate(String... authorities) {
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(new UsernamePasswordAuthenticationToken(
                "test-user",
                "not-used",
                Arrays.stream(authorities)
                        .map(SimpleGrantedAuthority::new)
                        .toList()));
        SecurityContextHolder.setContext(context);
    }

    @Configuration(proxyBeanMethods = false)
    @EnableMethodSecurity
    static class TestConfiguration {
        @Bean
        ServiceClientService serviceClientService() {
            return mock(ServiceClientService.class);
        }

        @Bean
        ServiceClientController serviceClientController(ServiceClientService serviceClientService) {
            return new ServiceClientController(serviceClientService);
        }
    }
}
