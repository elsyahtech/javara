package com.elsyah.tech.javara.unit.middleware.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;

import com.elsyah.tech.javara.middleware.security.JwtKeyMaterial;
import com.elsyah.tech.javara.middleware.security.JwtProperties;
import com.elsyah.tech.javara.middleware.security.JwtTokenConfiguration;
import com.elsyah.tech.javara.middleware.security.TokenTransport;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

class JwtKeyMaterialTests {
    private static final String ISSUER = "https://auth.example.test";
    private static final String AUDIENCE = "inventory-api";

    @Test
    void signsWithActiveKeyAndVerifiesCurrentAndOverlappingRotationKeys(@TempDir Path directory)
            throws Exception {
        KeyPair current = rsaKeyPair();
        KeyPair previous = rsaKeyPair();
        Path currentPrivate = writePrivateKey(directory.resolve("current-private.pem"), current);
        Path currentPublic = writePublicKey(directory.resolve("current-public.pem"), current);
        Path previousPublic = writePublicKey(directory.resolve("previous-public.pem"), previous);
        JwtProperties properties = jwtProperties(
                currentPrivate,
                currentPublic,
                "key-current",
                List.of(new JwtProperties.VerificationKey(
                        "key-previous", previousPublic.toUri().toString())));
        JwtKeyMaterial keyMaterial = JwtKeyMaterial.load(properties, new DefaultResourceLoader());
        JwtEncoder currentEncoder = new NimbusJwtEncoder(keyMaterial.jwkSource());
        JwtDecoder decoder = decoder(properties, keyMaterial);

        String currentToken = token(currentEncoder, "key-current");
        String previousToken = token(encoderFor(previous, "key-previous"), "key-previous");

        assertThat(decoder.decode(currentToken).getAudience()).containsExactly(AUDIENCE);
        assertThat(decoder.decode(previousToken).getAudience()).containsExactly(AUDIENCE);
        assertThat(keyMaterial.publicJwkSet().toJSONObject().toString())
                .doesNotContain("\"d\"");
        assertThat(keyMaterial.publicJwkSet().getKeys())
                .extracting(key -> key.getKeyID())
                .containsExactlyInAnyOrder("key-current", "key-previous");
    }

    @Test
    void rejectsMismatchedActivePublicAndPrivateKeys(@TempDir Path directory) throws Exception {
        KeyPair privatePair = rsaKeyPair();
        KeyPair unrelatedPublicPair = rsaKeyPair();
        Path privateKey = writePrivateKey(directory.resolve("private.pem"), privatePair);
        Path publicKey = writePublicKey(directory.resolve("public.pem"), unrelatedPublicPair);
        JwtProperties properties = jwtProperties(privateKey, publicKey, "active", List.of());

        assertThrows(
                IllegalArgumentException.class,
                () -> JwtKeyMaterial.load(properties, new DefaultResourceLoader()));
    }

    private static JwtDecoder decoder(JwtProperties properties, JwtKeyMaterial keyMaterial) {
        return new JwtTokenConfiguration().createJwtDecoder(
                properties,
                () -> null,
                () -> null,
                token -> true,
                keyMaterial,
                Clock.systemUTC());
    }

    private static String token(JwtEncoder encoder, String keyId) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .subject(UUID.randomUUID().toString())
                .audience(List.of(AUDIENCE))
                .issuedAt(now)
                .expiresAt(now.plusSeconds(60))
                .id(UUID.randomUUID().toString())
                .build();
        return encoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(SignatureAlgorithm.RS256).keyId(keyId).build(),
                claims)).getTokenValue();
    }

    private static JwtEncoder encoderFor(KeyPair keyPair, String keyId) {
        RSAKey signingKey = new RSAKey.Builder((java.security.interfaces.RSAPublicKey)
                        keyPair.getPublic())
                .privateKey((java.security.interfaces.RSAPrivateKey) keyPair.getPrivate())
                .keyID(keyId)
                .algorithm(JWSAlgorithm.RS256)
                .keyUse(KeyUse.SIGNATURE)
                .build();
        JWKSource<SecurityContext> source = new ImmutableJWKSet<>(new JWKSet(signingKey));
        return new NimbusJwtEncoder(source);
    }

    private static JwtProperties jwtProperties(
            Path privateKey,
            Path publicKey,
            String activeKeyId,
            List<JwtProperties.VerificationKey> verificationKeys) {
        return new JwtProperties(
                null,
                TokenTransport.BEARER,
                Duration.ofMinutes(5),
                Duration.ofDays(1),
                true,
                "Strict",
                "ACCESS_TOKEN",
                "REFRESH_TOKEN",
                true,
                ISSUER,
                AUDIENCE,
                privateKey.toUri().toString(),
                publicKey.toUri().toString(),
                activeKeyId,
                verificationKeys);
    }

    private static KeyPair rsaKeyPair() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        return generator.generateKeyPair();
    }

    private static Path writePrivateKey(Path path, KeyPair keyPair) throws Exception {
        return writePem(
                path,
                "PRIVATE KEY",
                keyPair.getPrivate().getEncoded());
    }

    private static Path writePublicKey(Path path, KeyPair keyPair) throws Exception {
        return writePem(path, "PUBLIC KEY", keyPair.getPublic().getEncoded());
    }

    private static Path writePem(Path path, String label, byte[] encoded) throws Exception {
        String body = Base64.getMimeEncoder(64, new byte[] {'\n'}).encodeToString(encoded);
        Files.writeString(path, "-----BEGIN " + label + "-----\n"
                + body + "\n-----END " + label + "-----\n");
        return path;
    }
}
