package com.elsyah.tech.javara.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import java.util.concurrent.TimeUnit;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.elsyah.tech.javara.entity.user.UserEntity;
import com.elsyah.tech.javara.middleware.ratelimit.LoginRateLimitProperties;
import com.elsyah.tech.javara.repository.auth.RefreshTokenRepository;
import com.elsyah.tech.javara.repository.user.UserRepository;
import com.elsyah.tech.javara.request.auth.LoginRequest;
import com.elsyah.tech.javara.request.user.UserRequest;
import com.elsyah.tech.javara.service.email.EmailDelivery;
import com.elsyah.tech.javara.service.user.UserRoleService;
import com.elsyah.tech.javara.testsupport.PostgresRedisTestSupport;

@SpringBootTest
@AutoConfigureMockMvc
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BootstrapAdminLoginIntegrationTests extends PostgresRedisTestSupport {
    private static final String LOGIN_RATE_LIMIT_KEY_PREFIX =
            "test:javara:bootstrap-admin-login:" + UUID.randomUUID();
    private static final String BOOTSTRAP_EMAIL =
            "bootstrap-integration-" + UUID.randomUUID() + "@example.test";
    private static final String BOOTSTRAP_PASSWORD =
            "Javara-Integration-" + UUID.randomUUID() + "-aA9!";
    private static final String TEST_USER_EMAIL =
            "lifecycle-integration-" + UUID.randomUUID() + "@example.test";
    private static final String TEST_USER_PASSWORD =
            "Javara-Integration-" + UUID.randomUUID() + "-bB8!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserRoleService userRoleService;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Autowired
    private LoginRateLimitProperties loginRateLimitProperties;

    @MockitoBean
    private EmailDelivery emailDelivery;

    @DynamicPropertySource
    static void registerBootstrapLoginProperties(DynamicPropertyRegistry registry) {
        registry.add("app.security.jwt.signing-key",
                () -> "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=");
        registry.add("app.security.jwt.transport", () -> "BEARER");
        registry.add("app.security.mfa.required", () -> false);
        registry.add("app.email.enabled", () -> true);
        registry.add("app.security.bootstrap-admin.enabled", () -> true);
        registry.add("app.security.bootstrap-admin.email", () -> BOOTSTRAP_EMAIL);
        registry.add("app.security.bootstrap-admin.password", () -> BOOTSTRAP_PASSWORD);
        registry.add("app.middleware.rate-limit.login.enabled", () -> true);
        registry.add("app.middleware.rate-limit.login.max-requests", () -> 10);
        registry.add("app.middleware.rate-limit.login.window", () -> "1m");
        registry.add(
                "app.middleware.rate-limit.login.key-prefix",
                () -> LOGIN_RATE_LIMIT_KEY_PREFIX);
    }

    @BeforeEach
    void clearLoginRateLimitKeys() {
        var keys = redisTemplate.keys(LOGIN_RATE_LIMIT_KEY_PREFIX + ":*");
        if (keys != null && !keys.isEmpty()) {
            redisTemplate.delete(keys);
        }
    }

    @Test
    void bootstrapAdminCanLoginAsAdminAndSendsNewSessionNotice() throws Exception {
        UserEntity bootstrapAdmin =
                userRepository.findGlobalByEmail(BOOTSTRAP_EMAIL).orElseThrow();
        assertThat(bootstrapAdmin.isEmailVerified()).isTrue();
        assertThat(userRoleService.assignedRolesForUser(bootstrapAdmin.getId()))
                .contains("ADMIN");

        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new LoginRequest(BOOTSTRAP_EMAIL, BOOTSTRAP_PASSWORD))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.role").value("ADMIN"))
                .andExpect(jsonPath("$.data.user.roles").value(hasItem("ADMIN")))
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.refreshToken").isNotEmpty())
                .andReturn();

        JsonNode loginData = objectMapper.readTree(loginResult.getResponse().getContentAsString())
                .path("data");
        String accessToken = loginData.path("accessToken").asText();
        assertThat(accessToken).isNotBlank();

        mockMvc.perform(get("/api/v1/auth/sessions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk());

        verify(emailDelivery).send(
                eq(BOOTSTRAP_EMAIL),
                eq("New JAVARA sign-in"),
                contains("A new JAVARA session was created for your account."));
    }

    @Test
    void adminCreatedUserCanSignInAndReceivesNoticeBeforeTestDataIsCleaned()
            throws Exception {
        assertThat(loginRateLimitProperties.enabled()).isTrue();
        assertThat(loginRateLimitProperties.maxRequests()).isEqualTo(10);
        assertThat(loginRateLimitProperties.window()).hasSeconds(60);
        assertThat(loginRateLimitProperties.keyPrefix()).isEqualTo(LOGIN_RATE_LIMIT_KEY_PREFIX);

        MvcResult adminLogin = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new LoginRequest(BOOTSTRAP_EMAIL, BOOTSTRAP_PASSWORD))))
                .andExpect(status().isOk())
                .andReturn();
        String adminAccessToken = objectMapper
                .readTree(adminLogin.getResponse().getContentAsString())
                .path("data")
                .path("accessToken")
                .asText();

        mockMvc.perform(post("/api/v1/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminAccessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new UserRequest(TEST_USER_EMAIL, TEST_USER_PASSWORD, true))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.email").value(TEST_USER_EMAIL));

        UserEntity createdUser = userRepository.findGlobalByEmail(TEST_USER_EMAIL).orElseThrow();
        assertThat(createdUser.isEmailVerified()).isTrue();
        assertThat(userRoleService.assignedRolesForUser(createdUser.getId()))
                .contains("USER");

        MvcResult userLogin = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new LoginRequest(TEST_USER_EMAIL, TEST_USER_PASSWORD))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.refreshToken").isNotEmpty())
                .andReturn();

        assertThat(userLogin.getResponse().getStatus()).isEqualTo(200);
        verify(emailDelivery).send(
                eq(TEST_USER_EMAIL),
                eq("New JAVARA sign-in"),
                contains("A new JAVARA session was created for your account."));
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM javara_user_sessions WHERE user_id = ?",
                Long.class,
                createdUser.getId()))
                .isEqualTo(1L);

        var loginRateLimitKeys =
                redisTemplate.keys(LOGIN_RATE_LIMIT_KEY_PREFIX + "*:ip:*");
        assertThat(loginRateLimitKeys)
                .as("Login limiter keys for configured prefix %s", LOGIN_RATE_LIMIT_KEY_PREFIX)
                .hasSize(1);
        String loginRateLimitKey = loginRateLimitKeys.iterator().next();
        assertThat(redisTemplate.opsForValue().get(loginRateLimitKey)).isEqualTo("2");
        assertThat(redisTemplate.getExpire(loginRateLimitKey, TimeUnit.MILLISECONDS))
                .isPositive()
                .isLessThanOrEqualTo(60_000L);
    }

    @AfterEach
    void cleanUpTestUsers() {
        clearLoginRateLimitKeys();
        cleanUpUser(TEST_USER_EMAIL, false);
    }

    @AfterAll
    void cleanUpBootstrapAdmin() {
        cleanUpUser(BOOTSTRAP_EMAIL, true);
    }

    private void cleanUpUser(String email, boolean platformAdmin) {
        userRepository.findGlobalByEmail(email).ifPresent(user -> {
            UUID userId = user.getId();
            if (platformAdmin) {
                jdbcTemplate.update(
                        "DELETE FROM javara_platform_administrators WHERE user_id = ?",
                        userId);
            }
            refreshTokenRepository.deleteByUserId(userId);
            userRepository.deleteById(userId);
            userRepository.flush();
            assertThat(userRepository.findById(userId)).isEmpty();
            assertThat(jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM javara_user_sessions WHERE user_id = ?",
                    Long.class,
                    userId))
                    .isZero();
            assertThat(jdbcTemplate.queryForObject(
                    """
                    SELECT COUNT(*)
                    FROM javara_refresh_tokens token
                    JOIN javara_user_sessions session ON session.id = token.session_id
                    WHERE session.user_id = ?
                    """,
                    Long.class,
                    userId))
                    .isZero();
        });
    }
}
