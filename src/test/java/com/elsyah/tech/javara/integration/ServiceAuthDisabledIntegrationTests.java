package com.elsyah.tech.javara.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import com.elsyah.tech.javara.testsupport.PostgresRedisTestSupport;

@SpringBootTest(properties = {
        "app.features.auth-api=true",
        "app.features.resource-server=true",
        "app.features.rate-limiting=false",
        "app.security.service-auth.enabled=false",
        "app.security.jwt.signing-key=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "app.security.jwt.transport=BEARER",
        "app.security.bootstrap-admin.enabled=false"
})
@AutoConfigureMockMvc
class ServiceAuthDisabledIntegrationTests extends PostgresRedisTestSupport {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private RequestMappingHandlerMapping requestMappingHandlerMapping;

    @Test
    void leavesAuthApiAvailableButDoesNotRegisterServiceClientManagementRoutes()
            throws Exception {
        Set<String> routes = requestMappingHandlerMapping.getHandlerMethods()
                .keySet()
                .stream()
                .flatMap(mapping -> mapping.getPatternValues().stream())
                .collect(java.util.stream.Collectors.toSet());

        assertThat(routes).contains("/api/v1/auth/login");
        assertThat(routes.stream().noneMatch(
                        path -> path.equals("/api/v1/service-clients")
                                || path.startsWith("/api/v1/service-clients/")))
                .isTrue();

        mockMvc.perform(post("/api/v1/service-clients")
                        .header("Authorization", "Bearer invalid"))
                .andExpect(status().isNotFound());
    }
}
