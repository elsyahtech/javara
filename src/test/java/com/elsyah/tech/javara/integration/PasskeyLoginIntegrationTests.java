package com.elsyah.tech.javara.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.Signature;
import java.security.spec.ECGenParameterSpec;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import com.webauthn4j.converter.util.ObjectConverter;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.elsyah.tech.javara.entity.auth.MfaChallengeEntity;
import com.elsyah.tech.javara.entity.auth.MfaChallengePurpose;
import com.elsyah.tech.javara.entity.auth.MfaMethod;
import com.elsyah.tech.javara.entity.user.UserEntity;
import com.elsyah.tech.javara.entity.user.UserRole;
import com.elsyah.tech.javara.middleware.security.MfaProperties;
import com.elsyah.tech.javara.repository.auth.MfaChallengeRepository;
import com.elsyah.tech.javara.repository.auth.RefreshTokenRepository;
import com.elsyah.tech.javara.repository.auth.UserMfaMethodRepository;
import com.elsyah.tech.javara.repository.user.UserRepository;
import com.elsyah.tech.javara.request.auth.LoginRequest;
import com.elsyah.tech.javara.service.auth.AuthService;
import com.elsyah.tech.javara.service.auth.AuthServiceResult;
import com.elsyah.tech.javara.service.user.UserRoleService;
import com.elsyah.tech.javara.testsupport.PostgresRedisTestSupport;
import com.elsyah.tech.javara.utils.security.PasswordHashService;

import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.web.webauthn.api.Bytes;
import org.springframework.security.web.webauthn.management.PublicKeyCredentialUserEntityRepository;
import org.springframework.security.web.webauthn.management.UserCredentialRepository;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(properties = {
        "app.name=Integration Portal",
        "app.security.jwt.signing-key=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "app.security.jwt.transport=BEARER",
        "app.security.bootstrap-admin.enabled=false",
        "app.security.mfa.enabled=true",
        "app.security.mfa.required=false",
        "app.security.mfa.default-method=WEBAUTHN",
        "app.security.mfa.allowed-methods=WEBAUTHN",
        "app.security.mfa.relying-party-id=localhost",
        "app.security.mfa.allowed-origins=http://localhost:8080",
        "app.security.mfa.recovery-mode=DISABLED",
        "app.middleware.rate-limit.login.max-requests=1000",
        "app.middleware.rate-limit.register.max-requests=100",
        "app.middleware.rate-limit.session-reauth.max-requests=100"
})
@AutoConfigureMockMvc
class PasskeyLoginIntegrationTests extends PostgresRedisTestSupport {
    private static final String PASSWORD = "passkey-current-password-123";
    private static final String RP_ID = "localhost";
    private static final String ORIGIN = "http://localhost:8080";
    private static final byte[] AAGUID = new byte[16];

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserMfaMethodRepository userMfaMethodRepository;

    @Autowired
    private MfaChallengeRepository mfaChallengeRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private PublicKeyCredentialUserEntityRepository webAuthnUserRepository;

    @Autowired
    private UserCredentialRepository webAuthnCredentialRepository;

    @Autowired
    private PasswordHashService passwordHashService;

    @Autowired
    private UserRoleService userRoleService;

    @Autowired
    private AuthService authService;

    @Autowired
    private MfaProperties mfaProperties;

    @Autowired
    private JwtDecoder jwtDecoder;

    @Autowired
    @Qualifier("mfaWebAuthnObjectMapper")
    private ObjectMapper webAuthnObjectMapper;

    private final List<UUID> createdUserIds = new ArrayList<>();

    @AfterEach
    void cleanUpUsers() {
        for (UUID userId : createdUserIds) {
            Bytes webAuthnUserId = webAuthnUserId(userId);
            webAuthnCredentialRepository.findByUserId(webAuthnUserId)
                    .forEach(credential ->
                            webAuthnCredentialRepository.delete(credential.getCredentialId()));
            mfaChallengeRepository.deleteByUserId(userId);
            userMfaMethodRepository.deleteByUserId(userId);
            refreshTokenRepository.deleteByUserId(userId);
            webAuthnUserRepository.delete(webAuthnUserId);
            userRepository.deleteById(userId);
        }
        createdUserIds.clear();
    }

    @Test
    void validAssertionCompletesPasskeyLoginAndPersistsConsumption() throws Exception {
        PasskeyLogin login = beginPasskeyLogin();
        JsonNode assertion = login.assertion(false);

        MvcResult response = mockMvc.perform(
                        verifyRequest(login.challengeId(), assertion, UUID.randomUUID().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.refreshToken").isNotEmpty())
                .andReturn();

        MfaChallengeEntity consumed = challenge(login.challengeId());
        assertNotNull(consumed.getConsumedAt());
        assertEquals(0, consumed.getAttempts());
        assertEquals(1, webAuthnCredentialRepository
                .findByCredentialId(login.credentialId()).getSignatureCount());
        assertEquals(1, refreshTokenRepository
                .findByUserIdAndRevokedAtIsNull(login.user().getId()).size());
        String accessToken = webAuthnObjectMapper.readTree(
                        response.getResponse().getContentAsString())
                .path("data")
                .path("accessToken")
                .asString();
        assertEquals(
                List.of("pwd", "hwk"),
                jwtDecoder.decode(accessToken).getClaimAsStringList("amr"));
    }

    @Test
    void ordinaryPasskeyEnrollmentCompletesRegistrationAndPersistsCredential() throws Exception {
        UserEntity user = createVerifiedUser(false);

        PasskeyCredential credential = enrollPasskey(user);

        assertTrue(userMfaMethodRepository
                .findByUserIdAndMethod(user.getId(), MfaMethod.WEBAUTHN)
                .orElseThrow()
                .isEnabled());
        assertEquals(
                webAuthnUserId(user.getId()),
                webAuthnCredentialRepository
                        .findByCredentialId(credential.credentialId())
                        .getUserEntityUserId());
    }

    @Test
    void requiredPasskeyEnrollmentCompletesRegistrationAndLogin() throws Exception {
        UserEntity user = createVerifiedUser(true);
        AuthServiceResult pending = authService.login(new LoginRequest(user.getEmail(), PASSWORD));
        assertEquals(HttpStatus.ACCEPTED, pending.status());
        UUID challengeId = pending.mfaChallenge().challengeId();
        MfaChallengeEntity challenge = challenge(challengeId);
        assertEquals(MfaChallengePurpose.REQUIRED_ENROLLMENT, challenge.getPurpose());
        PasskeyCredential credential = newTestCredential();
        JsonNode attestation = credential.attestation(challenge, webAuthnObjectMapper);
        String requestBody = webAuthnObjectMapper.writeValueAsString(Map.of(
                "challengeId", challengeId,
                "label", "required-integration-credential",
                "credential", attestation));

        MvcResult result = mockMvc.perform(post("/api/v1/auth/mfa/login/passkey/enroll")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.refreshToken").isNotEmpty())
                .andReturn();

        assertNotNull(challenge(challengeId).getConsumedAt());
        assertFalse(user(user.getId()).isMfaRecoveryRequired());
        assertTrue(userMfaMethodRepository
                .findByUserIdAndMethod(user.getId(), MfaMethod.WEBAUTHN)
                .orElseThrow()
                .isEnabled());
        assertEquals(1, refreshTokenRepository
                .findByUserIdAndRevokedAtIsNull(user.getId()).size());
        assertEquals(
                "pwd,hwk",
                refreshTokenRepository.findByUserIdAndRevokedAtIsNull(user.getId())
                        .getFirst()
                        .getAuthenticationMethods());
        assertEquals(
                credential.credentialId(),
                webAuthnCredentialRepository.findByUserId(webAuthnUserId(user.getId()))
                        .getFirst()
                        .getCredentialId());
        assertTrue(result.getResponse().getContentAsString().contains("Login successful"));
    }

    @Test
    void invalidSignatureIsRejectedAndPersistsOneFailedAttempt() throws Exception {
        PasskeyLogin login = beginPasskeyLogin();

        mockMvc.perform(verifyRequest(
                        login.challengeId(),
                        login.assertion(true),
                        UUID.randomUUID().toString()))
                .andExpect(status().isUnauthorized());

        MfaChallengeEntity rejected = challenge(login.challengeId());
        assertEquals(1, rejected.getAttempts());
        assertNull(rejected.getConsumedAt());
        assertEquals(1, user(login.user().getId()).getFailedMfaAttempts());
        assertEquals(0, webAuthnCredentialRepository
                .findByCredentialId(login.credentialId()).getSignatureCount());
        assertTrue(refreshTokenRepository
                .findByUserIdAndRevokedAtIsNull(login.user().getId()).isEmpty());
    }

    @Test
    void expiredChallengeIsRejectedWithoutAttemptOrAuthenticationEffects() throws Exception {
        PasskeyLogin login = beginPasskeyLogin();
        MfaChallengeEntity challenge = challenge(login.challengeId());
        challenge.setExpiresAt(Instant.now().minusSeconds(1));
        mfaChallengeRepository.saveAndFlush(challenge);

        mockMvc.perform(verifyRequest(
                        login.challengeId(),
                        login.assertion(false),
                        UUID.randomUUID().toString()))
                .andExpect(status().isUnauthorized());

        MfaChallengeEntity rejected = challenge(login.challengeId());
        assertEquals(0, rejected.getAttempts());
        assertNull(rejected.getConsumedAt());
        assertEquals(0, user(login.user().getId()).getFailedMfaAttempts());
        assertEquals(0, webAuthnCredentialRepository
                .findByCredentialId(login.credentialId()).getSignatureCount());
        assertTrue(refreshTokenRepository
                .findByUserIdAndRevokedAtIsNull(login.user().getId()).isEmpty());
    }

    @Test
    void maximumFailedAttemptsConsumeChallengeAndReplayHasNoAdditionalEffects()
            throws Exception {
        PasskeyLogin login = beginPasskeyLogin();
        MfaChallengeEntity challenge = challenge(login.challengeId());
        challenge.setAttempts(mfaProperties.maxAttempts() - 1);
        mfaChallengeRepository.saveAndFlush(challenge);
        String remoteAddress = UUID.randomUUID().toString();

        mockMvc.perform(verifyRequest(
                        login.challengeId(), login.assertion(true), remoteAddress))
                .andExpect(status().isUnauthorized());
        MfaChallengeEntity locked = challenge(login.challengeId());
        assertEquals(mfaProperties.maxAttempts(), locked.getAttempts());
        assertNotNull(locked.getConsumedAt());
        assertEquals(1, user(login.user().getId()).getFailedMfaAttempts());

        mockMvc.perform(verifyRequest(
                        login.challengeId(), login.assertion(false), remoteAddress))
                .andExpect(status().isUnauthorized());

        MfaChallengeEntity replayed = challenge(login.challengeId());
        assertEquals(mfaProperties.maxAttempts(), replayed.getAttempts());
        assertEquals(locked.getConsumedAt(), replayed.getConsumedAt());
        assertEquals(1, user(login.user().getId()).getFailedMfaAttempts());
        assertEquals(0, webAuthnCredentialRepository
                .findByCredentialId(login.credentialId()).getSignatureCount());
        assertTrue(refreshTokenRepository
                .findByUserIdAndRevokedAtIsNull(login.user().getId()).isEmpty());
    }

    @Test
    void concurrentValidAssertionsConsumeChallengeAndIssueTokensOnlyOnce() throws Exception {
        PasskeyLogin login = beginPasskeyLogin();
        JsonNode assertion = login.assertion(false);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<Integer> first = executor.submit(() ->
                    concurrentVerify(login.challengeId(), assertion, ready, start));
            Future<Integer> second = executor.submit(() ->
                    concurrentVerify(login.challengeId(), assertion, ready, start));
            assertTrue(ready.await(10, java.util.concurrent.TimeUnit.SECONDS));
            start.countDown();
            List<Integer> statuses = List.of(
                    first.get(30, java.util.concurrent.TimeUnit.SECONDS),
                    second.get(30, java.util.concurrent.TimeUnit.SECONDS));

            assertEquals(1, statuses.stream().filter(status -> status == HttpStatus.OK.value())
                    .count());
            assertEquals(1, statuses.stream()
                    .filter(status -> status == HttpStatus.UNAUTHORIZED.value()).count());
        } finally {
            start.countDown();
            executor.shutdownNow();
        }

        MfaChallengeEntity consumed = challenge(login.challengeId());
        assertNotNull(consumed.getConsumedAt());
        assertEquals(0, consumed.getAttempts());
        assertEquals(0, user(login.user().getId()).getFailedMfaAttempts());
        assertEquals(1, webAuthnCredentialRepository
                .findByCredentialId(login.credentialId()).getSignatureCount());
        assertEquals(1, refreshTokenRepository
                .findByUserIdAndRevokedAtIsNull(login.user().getId()).size());
    }

    private PasskeyLogin beginPasskeyLogin() throws Exception {
        UserEntity user = createVerifiedUser(false);
        PasskeyCredential credential = enrollPasskey(user);

        AuthServiceResult pending = authService.login(new LoginRequest(user.getEmail(), PASSWORD));
        assertEquals(HttpStatus.ACCEPTED, pending.status());
        UUID challengeId = pending.mfaChallenge().challengeId();
        return new PasskeyLogin(
                user,
                challengeId,
                challenge(challengeId),
                credential.credentialId(),
                credential.keyPair(),
                webAuthnObjectMapper);
    }

    private UserEntity createVerifiedUser(boolean recoveryRequired) {
        UserEntity user = new UserEntity();
        user.setId(UUID.randomUUID());
        user.setEmail("passkey-" + user.getId() + "@example.com");
        user.setPassword(passwordHashService.encode(PASSWORD));
        user.setIsActive(true);
        user.setEmailVerified(true);
        user.setMfaRecoveryRequired(recoveryRequired);
        userRepository.saveAndFlush(user);
        userRoleService.assignInitialRoles(user.getId(), List.of(UserRole.USER.name()));
        createdUserIds.add(user.getId());
        return user;
    }

    private PasskeyCredential enrollPasskey(UserEntity user) throws Exception {
        AuthServiceResult login = authService.login(new LoginRequest(user.getEmail(), PASSWORD));
        assertEquals(HttpStatus.OK, login.status());
        PasskeyCredential credential = newTestCredential();
        String optionsResponse = mockMvc.perform(
                        post("/api/v1/auth/mfa/passkeys/enroll/options")
                                .header("Authorization", "Bearer " + login.accessToken())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {"currentPassword":"%s"}
                                        """.formatted(PASSWORD)))
                .andExpect(status().isAccepted())
                .andReturn()
                .getResponse()
                .getContentAsString();
        UUID enrollmentChallengeId = UUID.fromString(webAuthnObjectMapper.readTree(optionsResponse)
                .path("data")
                .path("challengeId")
                .asString());
        MfaChallengeEntity enrollmentChallenge = challenge(enrollmentChallengeId);
        JsonNode attestation = credential.attestation(enrollmentChallenge, webAuthnObjectMapper);
        String requestBody = webAuthnObjectMapper.writeValueAsString(Map.of(
                "challengeId", enrollmentChallengeId,
                "label", "ordinary-integration-credential",
                "credential", attestation));

        mockMvc.perform(post("/api/v1/auth/mfa/passkeys/enroll")
                        .header("Authorization", "Bearer " + login.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk());

        assertNotNull(challenge(enrollmentChallengeId).getConsumedAt());
        assertEquals(
                credential.credentialId(),
                webAuthnCredentialRepository.findByUserId(webAuthnUserId(user.getId()))
                        .getFirst()
                        .getCredentialId());
        return credential;
    }

    private PasskeyCredential newTestCredential() throws Exception {
        KeyPairGenerator keyPairGenerator = KeyPairGenerator.getInstance("EC");
        keyPairGenerator.initialize(new ECGenParameterSpec("secp256r1"));
        KeyPair keyPair = keyPairGenerator.generateKeyPair();
        Bytes credentialId = Bytes.random();
        return new PasskeyCredential(credentialId, keyPair);
    }

    private static byte[] cosePublicKey(KeyPair keyPair) {
        java.security.interfaces.ECPublicKey publicKey =
                (java.security.interfaces.ECPublicKey) keyPair.getPublic();
        Map<Integer, Object> cose = new HashMap<>();
        cose.put(1, 2L);
        cose.put(3, -7L);
        cose.put(-1, 1L);
        cose.put(-2, unsignedFixedLength(publicKey.getW().getAffineX(), 32));
        cose.put(-3, unsignedFixedLength(publicKey.getW().getAffineY(), 32));
        return new ObjectConverter().getCborMapper().writeValueAsBytes(cose);
    }

    private static byte[] unsignedFixedLength(BigInteger value, int length) {
        byte[] source = value.toByteArray();
        int copyLength = Math.min(source.length, length);
        byte[] result = new byte[length];
        System.arraycopy(source, source.length - copyLength, result, length - copyLength, copyLength);
        return result;
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder verifyRequest(
            UUID challengeId, JsonNode credential, String remoteAddress) throws Exception {
        String body = webAuthnObjectMapper.writeValueAsString(
                Map.of("challengeId", challengeId, "credential", credential));
        return post("/api/v1/auth/mfa/login/passkey/verify")
                .with(request -> {
                    request.setRemoteAddr(remoteAddress);
                    return request;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);
    }

    private int concurrentVerify(
            UUID challengeId,
            JsonNode credential,
            CountDownLatch ready,
            CountDownLatch start) throws Exception {
        ready.countDown();
        assertTrue(start.await(10, java.util.concurrent.TimeUnit.SECONDS));
        MvcResult result = mockMvc.perform(
                        verifyRequest(challengeId, credential, UUID.randomUUID().toString()))
                .andReturn();
        return result.getResponse().getStatus();
    }

    private UserEntity user(UUID userId) {
        return userRepository.findById(userId).orElseThrow();
    }

    private MfaChallengeEntity challenge(UUID challengeId) {
        return mfaChallengeRepository.findById(challengeId).orElseThrow();
    }

    private static Bytes webAuthnUserId(UUID userId) {
        return new Bytes(ByteBuffer.allocate(16)
                .putLong(userId.getMostSignificantBits())
                .putLong(userId.getLeastSignificantBits())
                .array());
    }

    private static byte[] sha256(byte[] input) throws Exception {
        return MessageDigest.getInstance("SHA-256").digest(input);
    }

    private record PasskeyCredential(Bytes credentialId, KeyPair keyPair) {
        private JsonNode attestation(
                MfaChallengeEntity registrationChallenge,
                ObjectMapper objectMapper) throws Exception {
            String challenge = objectMapper.readTree(registrationChallenge.getOptionsJson())
                    .path("challenge")
                    .asString();
            byte[] clientData = """
                    {"type":"webauthn.create","challenge":"%s","origin":"%s","crossOrigin":false}
                    """.formatted(challenge, ORIGIN).getBytes(StandardCharsets.UTF_8);
            byte[] cosePublicKey = cosePublicKey(keyPair);
            byte[] registrationAuthenticatorData = ByteBuffer.allocate(
                            32 + 1 + 4 + AAGUID.length + 2 + credentialId.getBytes().length
                                    + cosePublicKey.length)
                    .put(sha256(RP_ID.getBytes(StandardCharsets.UTF_8)))
                    .put((byte) 0x45)
                    .putInt(0)
                    .put(AAGUID)
                    .putShort((short) credentialId.getBytes().length)
                    .put(credentialId.getBytes())
                    .put(cosePublicKey)
                    .array();
            byte[] attestationObject = new ObjectConverter().getCborMapper().writeValueAsBytes(
                    Map.of(
                            "fmt", "none",
                            "attStmt", Map.of(),
                            "authData", registrationAuthenticatorData));
            String credentialJson = """
                    {
                      "id":"%s",
                      "type":"public-key",
                      "rawId":"%s",
                      "response":{
                        "clientDataJSON":"%s",
                        "attestationObject":"%s",
                        "transports":["internal"]
                      }
                    }
                    """.formatted(
                    credentialId.toBase64UrlString(),
                    credentialId.toBase64UrlString(),
                    base64Url(clientData),
                    base64Url(attestationObject));
            return objectMapper.readTree(credentialJson);
        }
    }

    private record PasskeyLogin(
            UserEntity user,
            UUID challengeId,
            MfaChallengeEntity challenge,
            Bytes credentialId,
            KeyPair keyPair,
            ObjectMapper objectMapper) {
        private JsonNode assertion(boolean corruptSignature) throws Exception {
            String challenge = challengeOptions().get("challenge").asString();
            byte[] clientData = """
                    {"type":"webauthn.get","challenge":"%s","origin":"%s","crossOrigin":false}
                    """.formatted(challenge, ORIGIN).getBytes(StandardCharsets.UTF_8);
            byte[] authenticatorData = ByteBuffer.allocate(37)
                    .put(sha256(RP_ID.getBytes(StandardCharsets.UTF_8)))
                    .put((byte) 0x05)
                    .putInt(1)
                    .array();
            Signature signer = Signature.getInstance("SHA256withECDSA");
            signer.initSign(keyPair.getPrivate());
            signer.update(authenticatorData);
            signer.update(sha256(clientData));
            byte[] signature = signer.sign();
            if (corruptSignature) {
                signature[signature.length - 1] ^= 0x01;
            }
            String credentialJson = """
                    {
                      "id":"%s",
                      "type":"public-key",
                      "rawId":"%s",
                      "response":{
                        "clientDataJSON":"%s",
                        "authenticatorData":"%s",
                        "signature":"%s"
                      }
                    }
                    """.formatted(
                    credentialId.toBase64UrlString(),
                    credentialId.toBase64UrlString(),
                    base64Url(clientData),
                    base64Url(authenticatorData),
                    base64Url(signature));
            return objectMapper.readTree(credentialJson);
        }

        private JsonNode challengeOptions() throws Exception {
            return objectMapper.readTree(challenge.getOptionsJson());
        }
    }

    private static String base64Url(byte[] value) {
        return java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(value);
    }
}
