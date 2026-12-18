package com.elsyah.tech.javara.core.service.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;

import com.elsyah.tech.javara.core.config.JavaraProperties;
import com.elsyah.tech.javara.core.entity.identity.UserAccountEntity;
import com.elsyah.tech.javara.core.repository.authentication.AuthSessionRepository;
import com.elsyah.tech.javara.core.service.security.SessionJwtDecoderFactory;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;

class SessionJwtDecoderFactoryTests {

	private static final UUID ACCOUNT_ID = UUID.fromString("5b9c230d-ff2d-4ed8-b1cd-81715a607031");
	private static final UUID SESSION_ID = UUID.fromString("3807ae49-6822-49e9-9710-241fbfa25d1f");

	@TempDir
	Path temporaryDirectory;

	private KeyPair keyPair;
	private AuthSessionRepository authSessionRepository;
	private JwtDecoder decoder;

	@BeforeEach
	void setUp() throws Exception {
		KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
		generator.initialize(2048);
		keyPair = generator.generateKeyPair();
		Path publicKeyFile = temporaryDirectory.resolve("jwt-public.pem");
		Files.writeString(publicKeyFile, pem((RSAPublicKey) keyPair.getPublic()));

		authSessionRepository = mock(AuthSessionRepository.class);
		when(authSessionRepository.existsActiveSession(
				eq(SESSION_ID), eq(ACCOUNT_ID), eq(UserAccountEntity.Status.ACTIVE), any(Instant.class)))
				.thenReturn(true);
		decoder = SessionJwtDecoderFactory.create(
				jwtProperties(publicKeyFile), new DefaultResourceLoader(), authSessionRepository);
	}

	@Test
	void acceptsOnlyExpectedIssuerAudienceKeyAndActiveSession() throws Exception {
		Jwt decoded = decoder.decode(token(
				"issuer", "child-api", "key-1", Instant.now().plusSeconds(120)));

		assertEquals(ACCOUNT_ID.toString(), decoded.getSubject());
		assertEquals(SESSION_ID.toString(), decoded.getClaimAsString("sid"));
	}

	@Test
	void rejectsUnexpectedAudienceAndSigningKeyId() throws Exception {
		assertThrows(JwtException.class, () -> decoder.decode(token(
				"issuer", "other-api", "key-1", Instant.now().plusSeconds(120))));
		assertThrows(JwtException.class, () -> decoder.decode(token(
				"issuer", "child-api", "old-key", Instant.now().plusSeconds(120))));
		assertThrows(JwtException.class, () -> decoder.decode(token(
				"wrong-issuer", "child-api", "key-1", Instant.now().plusSeconds(120))));
	}

	@Test
	void rejectsExpiredTokensAndInactiveSessions() throws Exception {
		assertThrows(JwtException.class, () -> decoder.decode(token(
				"issuer", "child-api", "key-1", Instant.now().minusSeconds(120))));
		when(authSessionRepository.existsActiveSession(
				eq(SESSION_ID), eq(ACCOUNT_ID), eq(UserAccountEntity.Status.ACTIVE), any(Instant.class)))
				.thenReturn(false);
		assertThrows(JwtException.class, () -> decoder.decode(token(
				"issuer", "child-api", "key-1", Instant.now().plusSeconds(120))));
	}

	private JavaraProperties.Jwt jwtProperties(Path publicKeyFile) {
		return new JavaraProperties.Jwt(
				JavaraProperties.JwtAlgorithm.RS256,
				"https://issuer.example.test",
				"child-api",
				"",
				"",
				"key-1",
				publicKeyFile.toUri().toString(),
				publicKeyFile.toUri().toString(),
				java.time.Duration.ofMinutes(15),
				java.time.Duration.ofDays(30),
				JavaraProperties.JwtTransport.BEARER,
				true,
				"Strict",
				"ACCESS_TOKEN",
				"REFRESH_TOKEN");
	}

	private String token(String issuerHost, String audience, String keyId, Instant expiresAt)
			throws Exception {
		String issuer = issuerHost.equals("issuer")
				? "https://issuer.example.test"
				: "https://unexpected.example.test";
		JWTClaimsSet claims = new JWTClaimsSet.Builder()
				.subject(ACCOUNT_ID.toString())
				.issuer(issuer)
				.audience(audience)
				.issueTime(Date.from(Instant.now()))
				.expirationTime(Date.from(expiresAt))
				.claim("sid", SESSION_ID.toString())
				.build();
		SignedJWT signed = new SignedJWT(
				new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(keyId).build(), claims);
		signed.sign(new RSASSASigner((RSAPrivateKey) keyPair.getPrivate()));
		return signed.serialize();
	}

	private static String pem(RSAPublicKey publicKey) {
		String encoded = java.util.Base64.getMimeEncoder(64, new byte[] {'\n'})
				.encodeToString(publicKey.getEncoded());
		return "-----BEGIN PUBLIC KEY-----\n" + encoded + "\n-----END PUBLIC KEY-----\n";
	}
}
