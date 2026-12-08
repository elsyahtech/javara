package com.elsyah.tech.javara.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;
import org.springframework.security.oauth2.server.authorization.settings.ClientSettings;
import org.springframework.security.oauth2.server.authorization.settings.TokenSettings;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import tools.jackson.databind.ObjectMapper;

import com.elsyah.tech.javara.middleware.security.JwtProperties;
import com.elsyah.tech.javara.middleware.security.JwtTokenConfiguration;
import com.elsyah.tech.javara.middleware.security.ServiceAuthProperties;
import com.elsyah.tech.javara.request.auth.CreateServiceClientRequest;
import com.elsyah.tech.javara.response.auth.ProvisionedServiceClientResponse;
import com.elsyah.tech.javara.service.auth.ServiceClientService;
import com.elsyah.tech.javara.testsupport.PostgresRedisTestSupport;
import com.elsyah.tech.javara.utils.security.PasswordHashService;

@SpringBootTest(properties = {
        "app.features.auth-api=true",
        "app.features.resource-server=true",
        "app.features.rate-limiting=false",
        "app.security.bootstrap-admin.enabled=false",
        "app.security.service-auth.enabled=true",
        "app.security.service-auth.allowed-scopes[0]=service.read",
        "app.security.service-auth.write-scope-enabled=false",
        "app.security.jwt.signing-key=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "app.security.jwt.transport=BEARER"
})
@AutoConfigureMockMvc
class ServiceClientStoredWriteScopeDisabledIntegrationTests extends PostgresRedisTestSupport {
    private final String clientId = "legacy_" + UUID.randomUUID().toString().replace("-", "");
    private final String clientSecret = UUID.randomUUID().toString();
    private String newClientId;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private RegisteredClientRepository registeredClientRepository;

    @Autowired
    private JwtEncoder jwtEncoder;

    @Autowired
    private JwtProperties jwtProperties;

    @Autowired
    private PasswordHashService passwordHashService;

    @Autowired
    private ServiceClientService serviceClientService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @AfterEach
    void removeLegacyClient() {
        jdbcTemplate.update(
                "DELETE FROM javara_oauth2_registered_client WHERE client_id = ?",
                clientId);
        jdbcTemplate.update(
                "DELETE FROM javara_oauth2_registered_client WHERE client_id = ?",
                newClientId);
    }

    @Test
    void disabledWriteScopeRejectsNewAndLegacyGrantsAndTokensButAllowsReadScope() throws Exception {
        ProvisionedServiceClientResponse newClient = serviceClientService.provision(
                new CreateServiceClientRequest("new read-only client", Set.of("service.read")));
        newClientId = newClient.clientId();
        RegisteredClient legacyWriteClient = saveClient(
                clientId,
                clientSecret,
                "legacy write client",
                Set.of("service.read", "service.write"));

        assertTokenGranted(newClientId, newClient.clientSecret(), "service.read");
        assertScopeRejected(newClientId, newClient.clientSecret(), "service.write");
        assertTokenGranted(clientId, clientSecret, "service.read");
        assertScopeRejected(clientId, clientSecret, "service.write");

        String previouslyIssuedWriteToken = legacyWriteToken();
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .get("/api/v1/users")
                        .header("Authorization", "Bearer " + previouslyIssuedWriteToken))
                .andExpect(status().isUnauthorized());

        var enabledProperties = new ServiceAuthProperties(
                true,
                Duration.ofMinutes(5),
                Set.of("service.read"),
                true);
        var enabledDecoder = new JwtTokenConfiguration().createJwtDecoder(
                jwtProperties,
                () -> registeredClientRepository,
                () -> enabledProperties,
                token -> true,
                null,
                java.time.Clock.systemUTC());
        assertEquals(
                List.of("service.write"),
                enabledDecoder.decode(previouslyIssuedWriteToken).getClaimAsStringList("scope"));
        assertTrue(legacyWriteClient.getScopes().contains("service.write"));
    }

    private RegisteredClient saveClient(
            String id,
            String secret,
            String name,
            Set<String> scopes) {
        RegisteredClient client = RegisteredClient.withId(UUID.randomUUID().toString())
                .clientId(id)
                .clientIdIssuedAt(Instant.now())
                .clientSecret(passwordHashService.bcryptEncoder().encode(secret))
                .clientName(name)
                .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
                .authorizationGrantType(AuthorizationGrantType.CLIENT_CREDENTIALS)
                .scopes(registeredScopes -> registeredScopes.addAll(scopes))
                .clientSettings(ClientSettings.builder().build())
                .tokenSettings(TokenSettings.builder()
                        .accessTokenTimeToLive(Duration.ofMinutes(5))
                        .build())
                .build();
        registeredClientRepository.save(client);
        return registeredClientRepository.findByClientId(id);
    }

    private void assertTokenGranted(String id, String secret, String requestedScope) throws Exception {
        MvcResult granted = mockMvc.perform(post("/oauth2/token")
                        .header("Authorization", basic(id, secret))
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("grant_type", "client_credentials")
                        .param("scope", requestedScope))
                .andExpect(status().isOk())
                .andReturn();
        assertEquals(
                requestedScope,
                objectMapper.readTree(granted.getResponse().getContentAsString())
                        .path("scope")
                        .asString());
    }

    private void assertScopeRejected(String id, String secret, String requestedScope) throws Exception {
        MvcResult denied = mockMvc.perform(post("/oauth2/token")
                        .header("Authorization", basic(id, secret))
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("grant_type", "client_credentials")
                        .param("scope", requestedScope))
                .andExpect(status().isBadRequest())
                .andReturn();
        assertEquals(
                "invalid_scope",
                objectMapper.readTree(denied.getResponse().getContentAsString())
                        .path("error")
                        .asString());
    }

    private String legacyWriteToken() {
        Instant now = Instant.now();
        return jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(),
                JwtClaimsSet.builder()
                        .issuer(jwtProperties.issuer())
                        .subject(clientId)
                        .audience(List.of(jwtProperties.audience()))
                        .issuedAt(now)
                        .expiresAt(now.plusSeconds(60))
                        .id(UUID.randomUUID().toString())
                        .claim("principal_type", "service")
                        .claim("client_id", clientId)
                        .claim("client_revision", 0L)
                        .claim("scope", List.of("service.write"))
                        .build())).getTokenValue();
    }

    private static String basic(String clientId, String secret) {
        String credentials = clientId + ":" + secret;
        return "Basic " + Base64.getEncoder()
                .encodeToString(credentials.getBytes(StandardCharsets.UTF_8));
    }
}
