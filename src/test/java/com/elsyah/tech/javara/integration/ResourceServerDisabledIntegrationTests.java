package com.elsyah.tech.javara.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import com.elsyah.tech.javara.middleware.security.JwtProperties;
import com.elsyah.tech.javara.testsupport.PostgresRedisTestSupport;
import com.elsyah.tech.javara.middleware.feature.FeatureModulesProperties;

@SpringBootTest(properties = {
        "app.features.auth-api=false",
        "app.features.resource-server=false",
        "app.features.rate-limiting=false",
        "app.security.service-auth.enabled=false",
        "app.security.bootstrap-admin.enabled=false"
})
@AutoConfigureMockMvc
class ResourceServerDisabledIntegrationTests extends PostgresRedisTestSupport {
    private static final Set<String> PUBLIC_ROUTES_WHEN_AUTH_API_IS_DISABLED =
            Set.of("/", "/error");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ApplicationContext applicationContext;

    @Autowired
    private FeatureModulesProperties features;

    @Autowired
    private RequestMappingHandlerMapping requestMappingHandlerMapping;

    @Test
    void startsWithoutJwtConfigurationWhenResourceServerIsDisabled() throws Exception {
        assertThat(features.resourceServer()).isFalse();
        assertThat(applicationContext.getBeansOfType(JwtProperties.class))
                .isEmpty();
        mockMvc.perform(get("/")
                        .header("Authorization", "Bearer invalid"))
                .andExpect(status().isOk());
    }

    @Test
    void disabledAuthApiRoutesRemainUnmappedWhenResourceServerPermitsAllRequests()
            throws Exception {
        Set<String> registeredNonPublicRoutes = requestMappingHandlerMapping.getHandlerMethods()
                .keySet()
                .stream()
                .flatMap(mapping -> mapping.getPatternValues().stream())
                .filter(path -> !PUBLIC_ROUTES_WHEN_AUTH_API_IS_DISABLED.contains(path))
                .collect(Collectors.toSet());

        assertThat(registeredNonPublicRoutes)
                .as("route mappings while auth-api and resource-server are disabled")
                .isEmpty();

        mockMvc.perform(post("/api/v1/auth/login"))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/auth/mfa"))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/auth/sessions"))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/users"))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/roles"))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/v1/admin/tenant/invitations"))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/admin/role-audit"))
                .andExpect(status().isNotFound());
    }
}
