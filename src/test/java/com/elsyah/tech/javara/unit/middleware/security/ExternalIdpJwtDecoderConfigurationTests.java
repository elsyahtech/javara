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

    private String signedToken(
            String tokenIssuer,
            List<String> audiences,
            Instant expiresAt,
            Instant notBefore) throws Exception {
        Instant now = Instant.now();
        JWTClaimsSet.Builder claimsBuilder = new JWTClaimsSet.Builder()
                .issuer(tokenIssuer)
                .subject("external-subject")
                .audience(audiences)
                .issueTime(Date.from(now))
                .expirationTime(Date.from(expiresAt));
        if (notBefore != null) {
            claimsBuilder.notBeforeTime(Date.from(notBefore));
        }
        JWTClaimsSet claims = claimsBuilder.build();
        SignedJWT token = new SignedJWT(
                new JWSHeader.Builder(JWSAlgorithm.RS256)
                        .keyID(signingKey.getKeyID())
                        .build(),
                claims);
        token.sign(new RSASSASigner(signingKey.toPrivateKey()));
        return token.serialize();
    }
}
