package com.elsyah.tech.javara.integration;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import tools.jackson.databind.ObjectMapper;

import com.elsyah.tech.javara.entity.user.UserEntity;
import com.elsyah.tech.javara.entity.user.UserRole;
import com.elsyah.tech.javara.repository.auth.RefreshTokenRepository;
import com.elsyah.tech.javara.repository.auth.UserSessionRepository;
import com.elsyah.tech.javara.repository.user.UserRepository;
import com.elsyah.tech.javara.service.auth.AccessTokenService;
import com.elsyah.tech.javara.service.user.UserRoleService;
import com.elsyah.tech.javara.testsupport.PostgresRedisTestSupport;
import com.elsyah.tech.javara.testsupport.SessionTokenTestSupport;
import com.elsyah.tech.javara.middleware.security.ServiceClientTokenRevision;
import com.elsyah.tech.javara.utils.security.PasswordHashService;

@SpringBootTest(properties = {
        "app.features.auth-api=true",
        "app.features.resource-server=true",
        "app.features.rate-limiting=false",
        "app.security.jwt.transport=BEARER",
        "app.security.bootstrap-admin.enabled=false",
        "app.security.service-auth.enabled=true",
        "app.security.service-auth.allowed-scopes[0]=service.read",
        "app.security.service-auth.write-scope-enabled=true"
})
@AutoConfigureMockMvc
class ServiceClientCredentialsIntegrationTests extends PostgresRedisTestSupport {
    private static final String TEST_KEY_ID = "service-integration-test-key";
    private static final Path TEST_KEY_DIRECTORY = createTestKeyDirectory();

    @DynamicPropertySource
    static void configureJwtKeys(DynamicPropertyRegistry registry) {
        registry.add(
                "app.security.jwt.private-key-location",
                () -> TEST_KEY_DIRECTORY.resolve("private.pem").toUri().toString());
        registry.add(
                "app.security.jwt.public-key-location",
                () -> TEST_KEY_DIRECTORY.resolve("public.pem").toUri().toString());
        registry.add(
                "app.security.jwt.internal-hmac-key",
                () -> Base64.getEncoder().encodeToString(new byte[32]));
        registry.add("app.security.jwt.active-key-id", () -> TEST_KEY_ID);
        registry.add("app.security.jwt.user-claim-mappings.external_user_id", () -> "sub");
        registry.add("app.security.jwt.service-claim-mappings.service_name", () -> "client_id");
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AccessTokenService accessTokenService;

    @Autowired
    private JwtDecoder jwtDecoder;

    @Autowired
    private JwtAuthenticationConverter jwtAuthenticationConverter;

    @Autowired
    private RegisteredClientRepository registeredClientRepository;

    @Autowired
    private PasswordHashService passwordHashService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private UserSessionRepository userSessionRepository;

    @Autowired
    private UserRoleService userRoleService;

    @Autowired
    private ObjectMapper objectMapper;

    @AfterAll
    static void removeTestKeyDirectory() throws Exception {
        Files.deleteIfExists(TEST_KEY_DIRECTORY.resolve("private.pem"));
        Files.deleteIfExists(TEST_KEY_DIRECTORY.resolve("public.pem"));
        Files.deleteIfExists(TEST_KEY_DIRECTORY);
    }

    private String provisionedClientId;
    private final List<UUID> createdUserIds = new ArrayList<>();

    @Test
    void publishesPublicSigningKeyWithoutAuthentication() throws Exception {
        MvcResult result = mockMvc.perform(get("/.well-known/jwks.json"))
                .andExpect(status().isOk())
                .andReturn();

        var jwks = objectMapper.readTree(result.getResponse().getContentAsString());
        assertEquals(1, jwks.path("keys").size());
        var key = jwks.path("keys").get(0);
        assertEquals(TEST_KEY_ID, key.path("kid").asString());
        assertFalse(key.has("d"));
    }

    @AfterEach
    void revokeProvisionedClient() {
        if (provisionedClientId != null) {
            RegisteredClient client = registeredClientRepository.findByClientId(provisionedClientId);
            if (client != null) {
                registeredClientRepository.save(RegisteredClient.from(client)
                        .clientSecret(passwordHashService.bcryptEncoder().encode(UUID.randomUUID().toString()))
                        .clientSecretExpiresAt(java.time.Instant.now())
                        .build());
            }
        }
        for (UUID userId : createdUserIds) {
            refreshTokenRepository.deleteByUserId(userId);
            userRepository.deleteById(userId);
        }
        createdUserIds.clear();
    }

    @Test
    void adminCanProvisionRotateAndRevokeClientCredentialsWithoutCreatingUserRoles() throws Exception {
        String adminToken = userToken(UserRole.ADMIN);
        Jwt adminJwt = jwtDecoder.decode(adminToken);
        assertEquals(adminJwt.getSubject(), adminJwt.getClaimAsString("external_user_id"));
        mockMvc.perform(post("/api/v1/service-clients")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"inventory sync\",\"scopes\":[\"service.read\"]}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/service-clients")
                        .header("Authorization", "Bearer " + userToken(UserRole.USER))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"inventory sync\",\"scopes\":[\"service.read\"]}"))
                .andExpect(status().isForbidden());

        MvcResult created = mockMvc.perform(post("/api/v1/service-clients")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"inventory sync\",\"scopes\":[\"service.read\"]}"))
                .andExpect(status().isCreated())
                .andReturn();
        var createdData = objectMapper.readTree(created.getResponse().getContentAsString()).path("data");
        provisionedClientId = createdData.path("clientId").asString();
        String firstSecret = createdData.path("clientSecret").asString();
        assertFalse(provisionedClientId.isBlank());
        assertFalse(firstSecret.isBlank());

        mockMvc.perform(get("/api/v1/service-clients"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/service-clients")
                        .header("Authorization", "Bearer " + userToken(UserRole.USER)))
                .andExpect(status().isForbidden());

        MvcResult listed = mockMvc.perform(get("/api/v1/service-clients")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("page", "0")
                        .param("size", "100"))
                .andExpect(status().isOk())
                .andReturn();
        var listedBody = objectMapper.readTree(listed.getResponse().getContentAsString());
        var listedClients = listedBody.path("data");
        var listedClient = java.util.stream.StreamSupport.stream(listedClients.spliterator(), false)
                .filter(client -> provisionedClientId.equals(client.path("clientId").asString()))
                .findFirst()
                .orElseThrow();
        assertEquals("inventory sync", listedClient.path("name").asString());
        assertEquals("service.read", listedClient.path("scopes").get(0).asString());
        assertEquals("ACTIVE", listedClient.path("status").asString());
        assertFalse(listedClient.has("clientSecret"));
        assertFalse(listedClient.has("client_secret"));
        assertEquals(0, listedBody.path("page").asInt());
        assertEquals(100, listedBody.path("size").asInt());

        RegisteredClient stored = registeredClientRepository.findByClientId(provisionedClientId);
        assertNotNull(stored);
        assertNotEquals(firstSecret, stored.getClientSecret());
        assertTrue(passwordHashService.matches(firstSecret, stored.getClientSecret()));
        assertTrue(stored.getAuthorizationGrantTypes().contains(
                org.springframework.security.oauth2.core.AuthorizationGrantType.CLIENT_CREDENTIALS));
        assertFalse(stored.getAuthorizationGrantTypes().contains(
                org.springframework.security.oauth2.core.AuthorizationGrantType.AUTHORIZATION_CODE));
        assertTrue(stored.getClientAuthenticationMethods().contains(
                org.springframework.security.oauth2.core.ClientAuthenticationMethod.CLIENT_SECRET_BASIC));
        assertFalse(stored.getClientAuthenticationMethods().contains(
                org.springframework.security.oauth2.core.ClientAuthenticationMethod.CLIENT_SECRET_POST));

        mockMvc.perform(post("/oauth2/token")
                        .header("Authorization", basic(provisionedClientId, firstSecret))
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("grant_type", "refresh_token")
                        .param("refresh_token", "unused"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/oauth2/token")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("grant_type", "client_credentials")
                        .param("client_id", provisionedClientId)
                        .param("client_secret", firstSecret)
                        .param("scope", "service.read"))
                .andExpect(status().isUnauthorized());

        String oldJwt = token(provisionedClientId, firstSecret);
        Jwt decoded = jwtDecoder.decode(oldJwt);
        org.junit.jupiter.api.Assertions.assertEquals("service", decoded.getClaimAsString("principal_type"));
        org.junit.jupiter.api.Assertions.assertEquals(provisionedClientId, decoded.getClaimAsString("client_id"));
        assertEquals(0, ((Number) decoded.getClaim("client_revision")).intValue());
        assertEquals(List.of("javara-api"), decoded.getAudience());
        assertEquals("http://localhost:8080", decoded.getIssuer().toString());
        assertEquals(TEST_KEY_ID, decoded.getHeaders().get("kid"));
        assertEquals(provisionedClientId, decoded.getClaimAsString("service_name"));
        assertNull(decoded.getClaim("roles"));
        assertTrue(decoded.getClaimAsStringList("scope").contains("service.read"));

        AbstractAuthenticationToken serviceAuthentication =
                jwtAuthenticationConverter.convert(decoded);
        assertNotNull(serviceAuthentication);
        assertTrue(serviceAuthentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("SCOPE_service.read")));
        assertTrue(serviceAuthentication.getAuthorities().stream()
                .noneMatch(authority -> authority.getAuthority().equals("ROLE_ADMIN")
                        || authority.getAuthority().equals("ROLE_USER")));

        String updateBody = "{\"name\":\"inventory sync updated\",\"scopes\":[\"service.write\"]}";
        mockMvc.perform(put("/api/v1/service-clients/{clientId}", provisionedClientId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(put("/api/v1/service-clients/{clientId}", provisionedClientId)
                        .header("Authorization", "Bearer " + userToken(UserRole.USER))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody))
                .andExpect(status().isForbidden());

        MvcResult updated = mockMvc.perform(put("/api/v1/service-clients/{clientId}", provisionedClientId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody))
                .andExpect(status().isOk())
                .andReturn();
        var updatedData = objectMapper.readTree(updated.getResponse().getContentAsString()).path("data");
        assertEquals("inventory sync updated", updatedData.path("name").asString());
        assertEquals("service.write", updatedData.path("scopes").get(0).asString());
        assertEquals("ACTIVE", updatedData.path("status").asString());
        assertFalse(updatedData.has("clientSecret"));
        RegisteredClient updatedClient = registeredClientRepository.findByClientId(provisionedClientId);
        assertTrue(passwordHashService.matches(firstSecret, updatedClient.getClientSecret()));
        assertEquals(1L, ServiceClientTokenRevision.current(updatedClient));
        mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", "Bearer " + oldJwt))
                .andExpect(status().isUnauthorized());

        String updatedJwt = token(provisionedClientId, firstSecret, "service.write");
        assertEquals(1, ((Number) jwtDecoder.decode(updatedJwt).getClaim("client_revision")).intValue());
        mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", "Bearer " + updatedJwt))
                .andExpect(status().isForbidden());

        MvcResult rotated = mockMvc.perform(post("/api/v1/service-clients/{clientId}/rotate", provisionedClientId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn();
        String secondSecret = objectMapper.readTree(rotated.getResponse().getContentAsString())
                .path("data")
                .path("clientSecret")
                .asString();
        assertNotEquals(firstSecret, secondSecret);
        mockMvc.perform(post("/oauth2/token")
                        .header("Authorization", basic(provisionedClientId, firstSecret))
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("grant_type", "client_credentials")
                        .param("scope", "service.write"))
                .andExpect(status().isUnauthorized());

        String currentJwt = token(provisionedClientId, secondSecret, "service.write");
        mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", "Bearer " + currentJwt))
                .andExpect(status().isForbidden());

        MvcResult revokeResult = mockMvc.perform(delete("/api/v1/service-clients/{clientId}", provisionedClientId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn();
        var revokeResponse = objectMapper.readTree(revokeResult.getResponse().getContentAsString());
        assertEquals(200, revokeResponse.path("httpCode").asInt());
        assertTrue(revokeResponse.path("success").asBoolean());
        assertEquals("Service client revoked successfully", revokeResponse.path("message").asString());
        MvcResult listedAfterRevoke = mockMvc.perform(get("/api/v1/service-clients")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("size", "100"))
                .andExpect(status().isOk())
                .andReturn();
        var revokedClient = java.util.stream.StreamSupport.stream(
                        objectMapper.readTree(listedAfterRevoke.getResponse().getContentAsString())
                                .path("data")
                                .spliterator(),
                        false)
                .filter(client -> provisionedClientId.equals(client.path("clientId").asString()))
                .findFirst()
                .orElseThrow();
        assertEquals("REVOKED", revokedClient.path("status").asString());
        mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", "Bearer " + currentJwt))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/oauth2/token")
                        .header("Authorization", basic(provisionedClientId, secondSecret))
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("grant_type", "client_credentials")
                        .param("scope", "service.read"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void requestedScopesMustBeConfiguredForProvisioningAndUpdate() throws Exception {
        String adminToken = userToken(UserRole.ADMIN);
        mockMvc.perform(post("/api/v1/service-clients")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"unexpected scope\",\"scopes\":[\"service.admin\"]}"))
                .andExpect(status().isBadRequest());

        MvcResult created = mockMvc.perform(post("/api/v1/service-clients")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"valid scope\",\"scopes\":[\"service.read\"]}"))
                .andExpect(status().isCreated())
                .andReturn();
        provisionedClientId = objectMapper.readTree(created.getResponse().getContentAsString())
                .path("data")
                .path("clientId")
                .asString();

        mockMvc.perform(put("/api/v1/service-clients/{clientId}", provisionedClientId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"invalid update\",\"scopes\":[\"service.admin\"]}"))
                .andExpect(status().isBadRequest());
        RegisteredClient unchanged = registeredClientRepository.findByClientId(provisionedClientId);
        assertEquals("valid scope", unchanged.getClientName());
        assertEquals(Set.of("service.read"), unchanged.getScopes());
        assertEquals(0L, ServiceClientTokenRevision.current(unchanged));
    }

    private String token(String clientId, String secret) throws Exception {
        return token(clientId, secret, "service.read");
    }

    private String token(String clientId, String secret, String scope) throws Exception {
        MvcResult result = mockMvc.perform(post("/oauth2/token")
                        .header("Authorization", basic(clientId, secret))
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("grant_type", "client_credentials")
                        .param("scope", scope))
                .andExpect(status().isOk())
                .andReturn();
        var body = objectMapper.readTree(result.getResponse().getContentAsString());
        org.junit.jupiter.api.Assertions.assertEquals("Bearer", body.path("token_type").asString());
        assertTrue(body.path("expires_in").asLong() > 0);
        assertTrue(body.path("expires_in").asLong() <= 300);
        return body.path("access_token").asString();
    }

    private String userToken(UserRole role) {
        UserEntity user = new UserEntity();
        user.setId(UUID.randomUUID());
        user.setEmail("service-auth-" + UUID.randomUUID() + "@example.com");
        createdUserIds.add(user.getId());
        return SessionTokenTestSupport.issueAccessToken(
                user,
                userRepository,
                userRoleService,
                userSessionRepository,
                refreshTokenRepository,
                accessTokenService,
                passwordHashService,
                List.of(role.name()));
    }

    private static String basic(String clientId, String secret) {
        String credentials = clientId + ":" + secret;
        return "Basic " + java.util.Base64.getEncoder()
                .encodeToString(credentials.getBytes(StandardCharsets.UTF_8));
    }

    private static Path createTestKeyDirectory() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            KeyPair keyPair = generator.generateKeyPair();
            Path directory = Files.createTempDirectory("javara-jwt-integration-");
            Files.writeString(
                    directory.resolve("private.pem"),
                    toPem("PRIVATE KEY", keyPair.getPrivate().getEncoded()));
            Files.writeString(
                    directory.resolve("public.pem"),
                    toPem("PUBLIC KEY", keyPair.getPublic().getEncoded()));
            return directory;
        } catch (Exception exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    private static String toPem(String label, byte[] encoded) {
        String base64 = Base64.getMimeEncoder(64, new byte[] {'\n'}).encodeToString(encoded);
        return "-----BEGIN " + label + "-----\n"
                + base64
                + "\n-----END " + label + "-----\n";
    }
}
