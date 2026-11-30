package com.elsyah.tech.javara.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Primary;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import com.elsyah.tech.javara.middleware.ratelimit.AuthRateLimiter;
import com.elsyah.tech.javara.middleware.security.MfaProperties;
import com.elsyah.tech.javara.testsupport.PostgresRedisTestSupport;

@SpringBootTest(properties = {
        "app.features.auth-api=false",
        "app.features.resource-server=true",
        "app.features.rate-limiting=true",
        "app.security.service-auth.enabled=false",
        "app.security.jwt.signing-key=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "app.security.jwt.transport=BEARER",
        "app.security.bootstrap-admin.enabled=false"
})
@AutoConfigureMockMvc
@Import(FeatureModulesIntegrationTests.ExternalAuthorizationConfiguration.class)
class FeatureModulesIntegrationTests extends PostgresRedisTestSupport {
    private static final Set<String> PUBLIC_ROUTES_WITH_AUTH_AND_SERVICE_MODULES_DISABLED =
            Set.of("/", "/error");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ApplicationContext applicationContext;

    @Autowired
    private RequestMappingHandlerMapping requestMappingHandlerMapping;

    @Test
    void keepsResourceServerActiveWhileDisabledModuleEndpointsReturnNotFound() throws Exception {
        assertThat(applicationContext.getBean(JwtDecoder.class)).isNotNull();
        assertThat(applicationContext.getBeansOfType(AuthRateLimiter.class)).isEmpty();
        assertThat(applicationContext.getBeansOfType(MfaProperties.class)).isEmpty();

        mockMvc.perform(post("/api/v1/auth/login")
                        .header("Authorization", "Bearer invalid"))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/auth/mfa")
                        .header("Authorization", "Bearer invalid"))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", "Bearer invalid"))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/roles")
                        .header("Authorization", "Bearer invalid"))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/auth/sessions")
                        .header("Authorization", "Bearer invalid"))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/v1/auth/mfa/login/otp/verify")
                        .header("Authorization", "Bearer invalid"))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/v1/auth/invitations/accept")
                        .header("Authorization", "Bearer invalid"))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/v1/admin/tenant/invitations")
                        .header("Authorization", "Bearer invalid"))
                .andExpect(status().isNotFound());
        mockMvc.perform(get(
                        "/api/v1/admin/users/00000000-0000-0000-0000-000000000001/sessions")
                        .header("Authorization", "Bearer invalid"))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/admin/role-audit")
                        .header("Authorization", "Bearer invalid"))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/v1/service-clients")
                        .header("Authorization", "Bearer invalid"))
                .andExpect(status().isNotFound());
    }

    @Test
    void registersOnlyPublicRoutesWhenAuthAndServiceModulesAreDisabled() {
        Set<String> registeredNonPublicRoutes = requestMappingHandlerMapping.getHandlerMethods()
                .keySet()
                .stream()
                .flatMap(mapping -> mapping.getPatternValues().stream())
                .filter(path -> !path.startsWith("/test/external/"))
                .filter(path -> !PUBLIC_ROUTES_WITH_AUTH_AND_SERVICE_MODULES_DISABLED
                        .contains(path))
                .collect(Collectors.toSet());

        assertThat(registeredNonPublicRoutes)
                .as("route mappings while auth-api and service-auth are disabled")
                .isEmpty();
    }

    @Test
    void resourceServerStillAuthenticatesAndAppliesPreAuthorizeWithoutAuthApi()
            throws Exception {
        mockMvc.perform(get("/test/external/profile")
                        .header("Authorization", "Bearer read-token"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/test/external/profile")
                        .header("Authorization", "Bearer write-token"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/test/external/profile"))
                .andExpect(status().isUnauthorized());
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class ExternalAuthorizationConfiguration {
        @Bean
        @Primary
        JwtDecoder externalJwtDecoder() {
            return token -> {
                if (!token.equals("read-token") && !token.equals("write-token")) {
                    throw new JwtException("Invalid test token");
                }
                return Jwt.withTokenValue(token)
                        .header("alg", "none")
                        .claim("principal_type", "service")
                        .claim("scope", token.equals("read-token")
                                ? "profile:read"
                                : "profile:write")
                        .build();
            };
        }

        @Bean
        ExternalAuthorizationController externalAuthorizationController() {
            return new ExternalAuthorizationController();
        }
    }

    @RestController
    static class ExternalAuthorizationController {
        @GetMapping("/test/external/profile")
        @PreAuthorize("hasAuthority('SCOPE_profile:read')")
        String readProfile() {
            return "profile";
        }
    }
}
