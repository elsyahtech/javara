package com.elsyah.tech.javara.middleware.security;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.Signature;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jose.jwk.source.JWKSource;

/**
 * JwtKeyMaterial is a class for managing JWT key material.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-30
 * @contact: https://www.linkedin.com/in/elmansyah
 */
public final class JwtKeyMaterial {
    private static final byte[] KEY_CHECK =
            "javara-jwt-key-pair-check".getBytes(StandardCharsets.US_ASCII);

    private final String activeKeyId;
    private final JWKSet jwkSet;

    private JwtKeyMaterial(String activeKeyId, JWKSet jwkSet) {
        this.activeKeyId = activeKeyId;
        this.jwkSet = jwkSet;
    }

    public static JwtKeyMaterial load(
            JwtProperties properties, ResourceLoader resourceLoader) {
        if (!properties.usesAsymmetricSigning()) {
            throw new IllegalArgumentException("Asymmetric JWT key locations are not configured");
        }

        try {
            RSAPrivateKey privateKey = readPrivateKey(
                    resourceLoader.getResource(properties.privateKeyLocation()));
            RSAPublicKey publicKey = readPublicKey(
                    resourceLoader.getResource(properties.publicKeyLocation()));
            validateKeyPair(privateKey, publicKey);

            List<com.nimbusds.jose.jwk.JWK> keys = new ArrayList<>();
            keys.add(new RSAKey.Builder(publicKey)
                    .privateKey(privateKey)
                    .keyID(properties.activeKeyId())
                    .algorithm(JWSAlgorithm.RS256)
                    .keyUse(KeyUse.SIGNATURE)
                    .build());
            for (JwtProperties.VerificationKey verificationKey : properties.verificationKeys()) {
                RSAPublicKey previousPublicKey = readPublicKey(
                        resourceLoader.getResource(verificationKey.publicKeyLocation()));
                validatePublicKey(previousPublicKey);
                keys.add(new RSAKey.Builder(previousPublicKey)
                        .keyID(verificationKey.keyId())
                        .algorithm(JWSAlgorithm.RS256)
                        .keyUse(KeyUse.SIGNATURE)
                        .build());
            }
            return new JwtKeyMaterial(properties.activeKeyId(), new JWKSet(keys));
        } catch (IOException | java.security.GeneralSecurityException exception) {
            throw new IllegalStateException(
                    "Could not load or validate configured JAVARA RSA JWT keys", exception);
        }
    }

    public String activeKeyId() {
        return activeKeyId;
    }

    public JWKSource<SecurityContext> jwkSource() {
        return (selector, context) -> selector.select(jwkSet);
    }

    public JWKSet publicJwkSet() {
        return jwkSet.toPublicJWKSet();
    }

    private static RSAPrivateKey readPrivateKey(Resource resource)
            throws IOException, java.security.GeneralSecurityException {
        String pem = new String(resource.getInputStream().readAllBytes(), StandardCharsets.US_ASCII);
        byte[] der = decodePem(pem, "PRIVATE KEY");
        RSAPrivateKey key = (RSAPrivateKey) KeyFactory.getInstance("RSA")
                .generatePrivate(new PKCS8EncodedKeySpec(der));
        if (key.getModulus().bitLength() < 2048) {
            throw new IllegalArgumentException("RSA JWT signing keys must be at least 2048 bits");
        }
        return key;
    }

    private static RSAPublicKey readPublicKey(Resource resource)
            throws IOException, java.security.GeneralSecurityException {
        String pem = new String(resource.getInputStream().readAllBytes(), StandardCharsets.US_ASCII);
        byte[] der = decodePem(pem, "PUBLIC KEY");
        RSAPublicKey key = (RSAPublicKey) KeyFactory.getInstance("RSA")
                .generatePublic(new X509EncodedKeySpec(der));
        validatePublicKey(key);
        return key;
    }

    private static void validatePublicKey(RSAPublicKey key) {
        if (key.getModulus().bitLength() < 2048) {
            throw new IllegalArgumentException("RSA JWT verification keys must be at least 2048 bits");
        }
    }

    private static byte[] decodePem(String pem, String label) {
        String begin = "-----BEGIN " + label + "-----";
        String end = "-----END " + label + "-----";
        int start = pem.indexOf(begin);
        int finish = pem.indexOf(end);
        if (start < 0 || finish <= start) {
            throw new IllegalArgumentException("JWT key must be PEM encoded as " + label);
        }
        String encoded = pem.substring(start + begin.length(), finish)
                .replaceAll("\\s", "");
        return Base64.getDecoder().decode(encoded);
    }

    private static void validateKeyPair(RSAPrivateKey privateKey, RSAPublicKey publicKey)
            throws java.security.GeneralSecurityException {
        validatePublicKey(publicKey);
        Signature signer = Signature.getInstance("SHA256withRSA");
        signer.initSign(privateKey);
        signer.update(KEY_CHECK);
        byte[] signed = signer.sign();
        Signature verifier = Signature.getInstance("SHA256withRSA");
        verifier.initVerify(publicKey);
        verifier.update(KEY_CHECK);
        if (!verifier.verify(signed)) {
            throw new IllegalArgumentException(
                    "Configured JWT public and private keys do not form a matching pair");
        }
    }
}
