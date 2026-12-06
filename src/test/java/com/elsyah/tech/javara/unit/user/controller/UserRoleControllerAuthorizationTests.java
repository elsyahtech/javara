package com.elsyah.tech.javara.unit.user.controller;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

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
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import com.elsyah.tech.javara.controller.user.UserRoleController;
import com.elsyah.tech.javara.request.user.UserRoleAssignmentRequest;
import com.elsyah.tech.javara.service.user.UserRoleService;

@SpringJUnitConfig(UserRoleControllerAuthorizationTests.TestConfiguration.class)
class UserRoleControllerAuthorizationTests {
    @Autowired
    private UserRoleController controller;

    @Autowired
    private UserRoleService userRoleService;

    private UUID actorId;
    private UUID targetId;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();
        clearInvocations(userRoleService);
        actorId = UUID.randomUUID();
        targetId = UUID.randomUUID();
    }

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void roleAssignmentAuthorityCanReplaceUserRoles() {
        authenticate(actorId, "roles:assign");
        when(userRoleService.assignedRolesForUser(targetId))
                .thenReturn(List.of("USER"));

        var response = controller.replaceUserRoles(
                targetId,
                new UserRoleAssignmentRequest(List.of("USER")),
                jwt(actorId));

        verify(userRoleService).replaceUserRoles(
                targetId, actorId, List.of("USER"));
        verify(userRoleService).assignedRolesForUser(targetId);
        org.assertj.core.api.Assertions.assertThat(response.getData())
                .isEqualTo(List.of("USER"));
    }

    @Test
    void standardUserCannotReplaceAnotherUsersRoles() {
        authenticate(actorId, "users:read");

        assertThatThrownBy(() -> controller.replaceUserRoles(
                targetId,
                new UserRoleAssignmentRequest(List.of("USER")),
                jwt(actorId)))
                .isInstanceOf(AccessDeniedException.class);

        verifyNoInteractions(userRoleService);
    }

    private static void authenticate(UUID userId, String... authorities) {
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(new UsernamePasswordAuthenticationToken(
                userId.toString(),
                "not-used",
                Arrays.stream(authorities)
                        .map(SimpleGrantedAuthority::new)
                        .toList()));
        SecurityContextHolder.setContext(context);
    }

    private static Jwt jwt(UUID userId) {
        return Jwt.withTokenValue("unit-test")
                .header("alg", "none")
                .subject(userId.toString())
                .claim("javara_user_id", userId.toString())
                .build();
    }

    @Configuration(proxyBeanMethods = false)
    @EnableMethodSecurity
    static class TestConfiguration {
        @Bean
        UserRoleService userRoleService() {
            return mock(UserRoleService.class);
        }

        @Bean
        UserRoleController userRoleController(UserRoleService userRoleService) {
            return new UserRoleController(userRoleService);
        }
    }
}
