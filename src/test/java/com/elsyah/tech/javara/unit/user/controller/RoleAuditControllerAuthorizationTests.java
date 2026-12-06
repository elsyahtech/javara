package com.elsyah.tech.javara.unit.user.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import com.elsyah.tech.javara.controller.user.RoleAuditController;
import com.elsyah.tech.javara.exception.ApiException;
import com.elsyah.tech.javara.service.user.RoleAuditService;
import com.elsyah.tech.javara.service.user.RoleAuditService.AuditPage;

@SpringJUnitConfig(RoleAuditControllerAuthorizationTests.TestConfiguration.class)
class RoleAuditControllerAuthorizationTests {
    @Autowired
    private RoleAuditController controller;

    @Autowired
    private RoleAuditService roleAuditService;

    @BeforeEach
    void clearPriorAuthenticationAndInvocations() {
        SecurityContextHolder.clearContext();
        clearInvocations(roleAuditService);
    }

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void roleAssignmentAuthorityCanReadRoleAudit() {
        authenticate("roles:assign");
        when(roleAuditService.findEvents(0, 20))
                .thenReturn(new AuditPage(List.of(), 0, 20, 0, 0));

        assertThat(controller.findEvents(0, 20)).isNotNull();

        verify(roleAuditService).findEvents(0, 20);
    }

    @Test
    void platformRoleManagementAuthorityCanReadRoleAudit() {
        authenticate("platform:roles:manage");
        when(roleAuditService.findEvents(0, 20))
                .thenReturn(new AuditPage(List.of(), 0, 20, 0, 0));

        assertThat(controller.findEvents(0, 20)).isNotNull();

        verify(roleAuditService).findEvents(0, 20);
    }

    @Test
    void standardUserCannotReadRoleAudit() {
        authenticate("users:read");

        assertThatThrownBy(() -> controller.findEvents(0, 20))
                .isInstanceOf(AccessDeniedException.class);

        verifyNoInteractions(roleAuditService);
    }

    @Test
    void auditPaginationAcceptsValidPageAndMarksOutOfRangePageEmpty() {
        authenticate("roles:assign");
        when(roleAuditService.findEvents(1, 20))
                .thenReturn(new AuditPage(List.of(), 1, 20, 20, 1));

        var page = controller.findEvents(1, 20);

        assertThat(page.getAdditionalFields())
                .containsEntry("page", 1)
                .containsEntry("count", 0)
                .containsEntry("hasNext", false)
                .containsEntry("hasPrevious", true);
        verify(roleAuditService).findEvents(1, 20);
    }

    @Test
    void auditPaginationRejectsNegativePageAndOutOfRangeSize() {
        authenticate("roles:assign");

        assertThatThrownBy(() -> controller.findEvents(-1, 20))
                .isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> controller.findEvents(0, 101))
                .isInstanceOf(ApiException.class);

        verifyNoInteractions(roleAuditService);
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
        RoleAuditService roleAuditService() {
            return mock(RoleAuditService.class);
        }

        @Bean
        RoleAuditController roleAuditController(RoleAuditService roleAuditService) {
            return new RoleAuditController(roleAuditService);
        }
    }
}
