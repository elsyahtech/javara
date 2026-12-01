package com.elsyah.tech.javara.unit.middleware.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.net.InetSocketAddress;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;

import com.elsyah.tech.javara.middleware.security.ExternalIdpJwtDecoderConfiguration;
import com.elsyah.tech.javara.middleware.security.ExternalIdpProperties;
import com.elsyah.tech.javara.middleware.security.ExternalIdpProperties.Provider;

class ExternalIdpJwtDecoderConfigurationTests {
    private RSAKey signingKey;
    private HttpServer jwksServer;
    private String issuer;
    private JwtDecoder decoder;

    @BeforeEach
    void setUp() throws Exception {
        signingKey = new RSAKeyGenerator(2048).keyID("test-key").generate();
        jwksServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        jwksServer.createContext("/jwks", exchange -> {
            byte[] body = new JWKSet(signingKey.toPublicJWK())
                    .toString()
                    .getBytes(java.nio.charset.StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try (var output = exchange.getResponseBody()) {
                output.write(body);
            }
        });
        jwksServer.createContext("/", exchange -> {
            if (!exchange.getRequestURI().getPath().contains(".well-known/")) {
                exchange.sendResponseHeaders(404, -1);
                exchange.close();
                return;
            }
            int currentPort = jwksServer.getAddress().getPort();
            String discovery = """
                    {
                      "issuer": "%s",
                      "jwks_uri": "http://127.0.0.1:%d/jwks",
                      "authorization_endpoint": "http://127.0.0.1:%d/authorize",
                      "token_endpoint": "http://127.0.0.1:%d/token",
                      "response_types_supported": ["code"],
                      "subject_types_supported": ["public"],
                      "id_token_signing_alg_values_supported": ["RS256"]
                    }
                    """.formatted(issuer, currentPort, currentPort, currentPort);
            byte[] body = discovery.getBytes(java.nio.charset.StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try (var output = exchange.getResponseBody()) {
                output.write(body);
            }
        });
        jwksServer.start();
        int port = jwksServer.getAddress().getPort();
        issuer = "http://127.0.0.1:" + port + "/issuer";
        Provider provider = new Provider(
                "test-idp",
                issuer,
                "http://127.0.0.1:" + port + "/jwks",
                List.of("javara-api"),
                null,
                null,
                Map.of(),
                null,
                null,
                null);
        decoder = new ExternalIdpJwtDecoderConfiguration()
                .externalIdpJwtDecoder(new ExternalIdpProperties(true, List.of(provider), null));
    }

    @AfterEach
    void tearDown() {
        if (jwksServer != null) {
            jwksServer.stop(0);
        }
    }

    @Test
    void verifiesSignatureIssuerAudienceAndRequiredClaims() throws Exception {
        var decoded = decoder.decode(signedToken(
                issuer, List.of("javara-api"), Instant.now().plusSeconds(300), null));

        assertThat(decoded.getIssuer().toString()).isEqualTo(issuer);
        assertThat(decoded.getSubject()).isEqualTo("external-subject");

        assertThrows(
                JwtException.class,
                () -> decoder.decode(signedToken(
                        issuer,
                        List.of("different-api"),
                        Instant.now().plusSeconds(300),
                        null)));
        assertThrows(
                JwtException.class,
                () -> decoder.decode(signedToken(
                        "http://untrusted.example/issuer",
                        List.of("javara-api"),
                        Instant.now().plusSeconds(300),
                        null)));
        assertThrows(
                JwtException.class,
                () -> decoder.decode(signedToken(
                        issuer, List.of("javara-api"), Instant.now().minusSeconds(1), null)));
        assertThrows(
                JwtException.class,
                () -> decoder.decode(signedToken(
                        issuer,
                        List.of("javara-api"),
                        Instant.now().plusSeconds(300),
                        Instant.now().plusSeconds(300))));
        String[] parts = signedToken(
                        issuer, List.of("javara-api"), Instant.now().plusSeconds(300), null)
                .split("\\.");
        parts[2] = (parts[2].startsWith("A") ? "B" : "A") + parts[2].substring(1);
        assertThrows(JwtException.class, () -> decoder.decode(String.join(".", parts)));
    }

    @Test
    void rejectsTokensMissingSubjectOrExpiry() throws Exception {
        assertThrows(
                JwtException.class,
                () -> decoder.decode(signedToken(
                        issuer,
                        List.of("javara-api"),
                        Instant.now().plusSeconds(300),
                        null,
                        null,
                        true,
                        JWSAlgorithm.RS256,
                        signingKey)));
        assertThrows(
                JwtException.class,
                () -> decoder.decode(signedToken(
                        issuer,
                        List.of("javara-api"),
                        null,
                        null,
                        "external-subject",
                        false,
                        JWSAlgorithm.RS256,
                        signingKey)));
    }

    @Test
    void rejectsUnsupportedSigningAlgorithm() throws Exception {
        String token = signedToken(
                issuer,
                List.of("javara-api"),
                Instant.now().plusSeconds(300),
                null,
                "external-subject",
                true,
                JWSAlgorithm.RS512,
                signingKey);

        assertThrows(JwtException.class, () -> decoder.decode(token));
    }

    @Test
    void selectsTheDecoderForTheTokenIssuer() throws Exception {
        int port = jwksServer.getAddress().getPort();
        String jwksUri = "http://127.0.0.1:" + port + "/jwks";
        String firstIssuer = "http://127.0.0.1:" + port + "/first";
        String secondIssuer = "http://127.0.0.1:" + port + "/second";
        JwtDecoder multiIssuerDecoder = new ExternalIdpJwtDecoderConfiguration()
                .externalIdpJwtDecoder(new ExternalIdpProperties(
                        true,
                        List.of(
                                provider("first-idp", firstIssuer, jwksUri, "first-api"),
                                provider("second-idp", secondIssuer, jwksUri, "second-api")),
                        null));

        assertThat(multiIssuerDecoder.decode(signedToken(
                        firstIssuer,
                        List.of("first-api"),
                        Instant.now().plusSeconds(300),
                        null))
                .getIssuer().toString()).isEqualTo(firstIssuer);
        assertThat(multiIssuerDecoder.decode(signedToken(
                        secondIssuer,
                        List.of("second-api"),
                        Instant.now().plusSeconds(300),
                        null))
                .getIssuer().toString()).isEqualTo(secondIssuer);
        assertThrows(
                JwtException.class,
                () -> multiIssuerDecoder.decode(signedToken(
                        firstIssuer,
                        List.of("second-api"),
                        Instant.now().plusSeconds(300),
                        null)));
    }

    @Test
    void supportsIssuerDiscoveryWhenJwksUriIsNotConfigured() throws Exception {
        Provider discoveryProvider = new Provider(
                "discovery-idp",
                issuer,
                null,
                List.of("javara-api"),
                null,
                null,
                Map.of(),
                null,
                null,
                null);
        JwtDecoder discoveryDecoder = new ExternalIdpJwtDecoderConfiguration()
                .externalIdpJwtDecoder(
                        new ExternalIdpProperties(true, List.of(discoveryProvider), null));

        assertThat(discoveryDecoder.decode(signedToken(
                        issuer,
                        List.of("javara-api"),
                        Instant.now().plusSeconds(300),
                        null))
                .getIssuer().toString()).isEqualTo(issuer);
    }

    @Test
    void refreshesJwksWhenAnUnknownKeyIdAppears() throws Exception {
        decoder.decode(signedToken(
                issuer, List.of("javara-api"), Instant.now().plusSeconds(300), null));
        signingKey = new RSAKeyGenerator(2048).keyID("rotated-key").generate();

        assertThat(decoder.decode(signedToken(
                        issuer,
                        List.of("javara-api"),
                        Instant.now().plusSeconds(300),
                        null))
                .getSubject()).isEqualTo("external-subject");
    }

    @Test
    void usesCachedKeyDuringJwksOutageAndRejectsAnUnknownKey() throws Exception {
        String cachedToken =
                signedToken(issuer, List.of("javara-api"), Instant.now().plusSeconds(300), null);
        decoder.decode(cachedToken);
        jwksServer.stop(0);

        assertThat(decoder.decode(cachedToken).getSubject()).isEqualTo("external-subject");
        RSAKey unknownKey = new RSAKeyGenerator(2048).keyID("unknown-key").generate();
        assertThrows(
                JwtException.class,
                () -> decoder.decode(signedToken(
                        issuer,
                        List.of("javara-api"),
                        Instant.now().plusSeconds(300),
                        null,
                        "external-subject",
                        true,
                        JWSAlgorithm.RS256,
                        unknownKey)));
    }

    private String signedToken(
            String tokenIssuer,
            List<String> audiences,
            Instant expiresAt,
            Instant notBefore) throws Exception {
        return signedToken(
                tokenIssuer,
                audiences,
                expiresAt,
                notBefore,
                "external-subject",
                true,
                JWSAlgorithm.RS256,
                signingKey);
    }

    private String signedToken(
            String tokenIssuer,
            List<String> audiences,
            Instant expiresAt,
            Instant notBefore,
            String subject,
            boolean includeExpiry,
            JWSAlgorithm algorithm,
            RSAKey key) throws Exception {
        Instant now = Instant.now();
        JWTClaimsSet.Builder claimsBuilder = new JWTClaimsSet.Builder()
                .issuer(tokenIssuer)
                .audience(audiences)
                .issueTime(Date.from(now));
        if (subject != null) {
            claimsBuilder.subject(subject);
        }
        if (includeExpiry) {
            claimsBuilder.expirationTime(Date.from(expiresAt));
        }
        if (notBefore != null) {
            claimsBuilder.notBeforeTime(Date.from(notBefore));
        }
        JWTClaimsSet claims = claimsBuilder.build();
        SignedJWT token = new SignedJWT(
                new JWSHeader.Builder(algorithm)
                        .keyID(key.getKeyID())
                        .build(),
                claims);
        token.sign(new RSASSASigner(key.toPrivateKey()));
        return token.serialize();
    }

    private static Provider provider(
            String id, String issuer, String jwksUri, String audience) {
        return new Provider(
                id,
                issuer,
                jwksUri,
                List.of(audience),
                null,
                null,
                Map.of(),
                null,
                null,
                null);
    }
}
