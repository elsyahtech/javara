package com.elsyah.tech.javara.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;

import com.elsyah.tech.javara.entity.user.UserEntity;
import com.elsyah.tech.javara.entity.user.UserRole;
import com.elsyah.tech.javara.repository.auth.MfaChallengeRepository;
import com.elsyah.tech.javara.repository.auth.RefreshTokenRepository;
import com.elsyah.tech.javara.repository.auth.UserMfaMethodRepository;
import com.elsyah.tech.javara.repository.user.UserRepository;
import com.elsyah.tech.javara.service.auth.AuthService;
import com.elsyah.tech.javara.service.auth.AuthServiceResult;
import com.elsyah.tech.javara.service.user.UserRoleService;
import com.elsyah.tech.javara.testsupport.PostgresRedisTestSupport;
import com.elsyah.tech.javara.utils.security.PasswordHashService;
import com.elsyah.tech.javara.request.auth.LoginRequest;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(properties = {
        "app.name=SMTP Integration Portal",
        "app.branding.powered-by=JAVARA",
        "app.security.jwt.signing-key=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "app.security.jwt.transport=BEARER",
        "app.security.bootstrap-admin.enabled=false",
        "app.middleware.rate-limit.session-reauth.max-requests=100",
        "app.email.enabled=true",
        "app.email.from-address=notifications@example.com",
        "app.email.public-base-url=http://localhost:8080",
        "spring.mail.username=",
        "spring.mail.password=",
        "spring.mail.properties.mail.smtp.auth=false",
        "spring.mail.properties.mail.smtp.starttls.enable=false"
})
@AutoConfigureMockMvc
class EmailSmtpIntegrationTests extends PostgresRedisTestSupport {
    private static final int SMTP_PORT = 1025;
    private static final int API_PORT = 8025;
    private static final GenericContainer<?> MAILPIT =
            new GenericContainer<>(DockerImageName.parse("axllent/mailpit:v1.27.8"))
                    .withExposedPorts(SMTP_PORT, API_PORT)
                    .waitingFor(Wait.forHttp("/api/v1/info").forPort(API_PORT));
    private static final HttpClient HTTP_CLIENT = HttpClient.newHttpClient();
    private static final Duration MAIL_TIMEOUT = Duration.ofSeconds(10);

    static {
        MAILPIT.start();
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private MfaChallengeRepository mfaChallengeRepository;

    @Autowired
    private UserMfaMethodRepository userMfaMethodRepository;

    @Autowired
    private PasswordHashService passwordHashService;

    @Autowired
    private UserRoleService userRoleService;

    @Autowired
    private AuthService authService;

    @Autowired
    @Qualifier("mfaWebAuthnObjectMapper")
    private ObjectMapper objectMapper;

    private final List<UUID> createdUserIds = new ArrayList<>();

    @DynamicPropertySource
    static void configureMailpit(DynamicPropertyRegistry registry) {
        registry.add("spring.mail.host", MAILPIT::getHost);
        registry.add("spring.mail.port", () -> MAILPIT.getMappedPort(SMTP_PORT));
    }

    @AfterEach
    void cleanUpUsers() {
        for (UUID userId : createdUserIds) {
            mfaChallengeRepository.deleteByUserId(userId);
            userMfaMethodRepository.deleteByUserId(userId);
            refreshTokenRepository.deleteByUserId(userId);
            userRepository.deleteById(userId);
        }
        createdUserIds.clear();
    }

    @Test
    void emailOtpEnrollmentDeliversCodeThroughSmtpAndAcceptsIt() throws Exception {
        String password = "smtp-test-password-123";
        UserEntity user = createVerifiedUser(password);
        AuthServiceResult login = authService.login(new LoginRequest(user.getEmail(), password));
        assertEquals(HttpStatus.OK, login.status());

        String enrollmentResponse = mockMvc.perform(post("/api/v1/auth/mfa/email/enroll")
                        .header("Authorization", "Bearer " + login.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword":"%s"}
                                """.formatted(password)))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.data.action").value("ENROLL"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        UUID challengeId = UUID.fromString(objectMapper.readTree(enrollmentResponse)
                .path("data")
                .path("challengeId")
                .asText());

        JsonNode email = awaitEnrollmentEmail(user.getEmail());
        assertEquals(
                "Your SMTP Integration Portal MFA enrollment code",
                email.path("Subject").asText());
        String body = email.path("Text").asText();
        String marker = "Use this one-time code to enroll email OTP MFA for your "
                + "SMTP Integration Portal account: ";
        int codeStart = body.indexOf(marker) + marker.length();
        assertTrue(
                codeStart >= marker.length(),
                "Enrollment email must contain its purpose-specific code");
        String code = body.substring(codeStart, codeStart + 8);
        assertTrue(code.matches("[0-9]{8}"));
        assertTrue(body.contains("This code is only for MFA setup and cannot be used to sign in."));

        mockMvc.perform(post("/api/v1/auth/mfa/email/enroll/verify")
                        .header("Authorization", "Bearer " + login.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"challengeId":"%s","code":"%s"}
                                """.formatted(challengeId, code)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.enabled").value(true))
                .andExpect(jsonPath("$.data.preferredMethod").value("EMAIL_OTP"));
    }

    private UserEntity createVerifiedUser(String password) {
        UserEntity user = new UserEntity();
        user.setId(UUID.randomUUID());
        user.setEmail("smtp-" + user.getId() + "@example.com");
        user.setPassword(passwordHashService.encode(password));
        user.setIsActive(true);
        user.setEmailVerified(true);
        userRepository.saveAndFlush(user);
        userRoleService.assignInitialRoles(user.getId(), List.of(UserRole.USER.name()));
        createdUserIds.add(user.getId());
        return user;
    }

    private JsonNode awaitEnrollmentEmail(String recipient) throws Exception {
        URI messagesUri = URI.create(
                "http://%s:%d/api/v1/messages".formatted(
                        MAILPIT.getHost(), MAILPIT.getMappedPort(API_PORT)));
        long deadline = System.nanoTime() + MAIL_TIMEOUT.toNanos();
        do {
            HttpResponse<String> response = HTTP_CLIENT.send(
                    HttpRequest.newBuilder(messagesUri).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            assertEquals(200, response.statusCode(), "Mailpit message API should be available");
            JsonNode messages = objectMapper.readTree(response.body()).path("messages");
            for (JsonNode message : messages) {
                boolean addressedToRecipient = false;
                for (JsonNode address : message.path("To")) {
                    if (address.path("Address").asText().equals(recipient)) {
                        addressedToRecipient = true;
                        break;
                    }
                }
                if (message.path("Subject").asText()
                                .equals("Your SMTP Integration Portal MFA enrollment code")
                        && addressedToRecipient) {
                    String messageId = message.path("ID").asText();
                    URI messageUri = URI.create(
                            "http://%s:%d/api/v1/message/%s".formatted(
                                    MAILPIT.getHost(),
                                    MAILPIT.getMappedPort(API_PORT),
                                    messageId));
                    HttpResponse<String> fullMessage = HTTP_CLIENT.send(
                            HttpRequest.newBuilder(messageUri).GET().build(),
                            HttpResponse.BodyHandlers.ofString());
                    assertEquals(
                            200,
                            fullMessage.statusCode(),
                            "Mailpit should return the full email");
                    return objectMapper.readTree(fullMessage.body());
                }
            }
            Thread.sleep(100);
        } while (System.nanoTime() < deadline);
        throw new AssertionError("Enrollment email was not delivered to the Mailpit SMTP server");
    }
}
