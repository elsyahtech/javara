package com.elsyah.tech.javara.unit.middleware.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.InsufficientAuthenticationException;

import com.elsyah.tech.javara.middleware.security.ApiAuthenticationEntryPoint;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

class ApiAuthenticationEntryPointTests {
    @Test
    void writesUnauthorizedApiResponseForUnauthenticatedRequest() throws Exception {
        ObjectMapper objectMapper = new ObjectMapper();
        ApiAuthenticationEntryPoint entryPoint =
                new ApiAuthenticationEntryPoint(objectMapper);

        for (String protectedPath : new String[]{
                "/api/v1/auth/sessions",
                "/api/v1/users/me",
                "/api/v1/roles"
        }) {
            MockHttpServletResponse response = new MockHttpServletResponse();
            entryPoint.commence(
                    new MockHttpServletRequest("GET", protectedPath),
                    response,
                    new InsufficientAuthenticationException("Unauthenticated"));

            JsonNode body = objectMapper.readTree(response.getContentAsString());
            assertThat(response.getStatus()).isEqualTo(401);
            assertThat(response.getContentType()).isEqualTo("application/json");
            assertThat(body.path("httpCode").asInt()).isEqualTo(401);
            assertThat(body.path("success").asBoolean()).isFalse();
            assertThat(body.path("error").asText())
                    .isEqualTo("Authentication is required");
            assertThat(body.has("message")).isFalse();
        }
    }
}
