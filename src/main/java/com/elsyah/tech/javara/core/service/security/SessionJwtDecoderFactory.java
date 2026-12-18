package com.elsyah.tech.javara.core.service.security;

import java.io.IOException;
import java.io.InputStream;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;

import com.elsyah.tech.javara.core.config.JavaraProperties;
import com.elsyah.tech.javara.core.entity.identity.UserAccountEntity;
import com.elsyah.tech.javara.core.repository.authentication.AuthSessionRepository;

public final class SessionJwtDecoderFactory {
	private SessionJwtDecoderFactory() {
	}

	public static JwtDecoder create(
			JavaraProperties.Jwt properties,
			ResourceLoader resourceLoader,
			AuthSessionRepository authSessionRepository) {
		RSAPublicKey publicKey = loadPublicKey(resourceLoader.getResource(properties.publicKeyLocation()));
		NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey(publicKey)
				.signatureAlgorithm(SignatureAlgorithm.RS256)
				.build();
		OAuth2TokenValidator<Jwt> issuerAndTimeValidator =
				JwtValidators.createDefaultWithIssuer(properties.issuer());
		OAuth2TokenValidator<Jwt> audienceValidator =
				new JwtClaimValidator<List<String>>("aud", audience ->
						audience != null && audience.size() == 1
								&& audience.getFirst().equals(properties.audience()));
		OAuth2TokenValidator<Jwt> keyIdValidator = token -> {
			Object kid = token.getHeaders().get("kid");
			return properties.activeKeyId() != null
					&& !properties.activeKeyId().isBlank()
					&& properties.activeKeyId().equals(kid)
					? OAuth2TokenValidatorResult.success()
					: failure("Token signing key identifier is invalid");
		};
		OAuth2TokenValidator<Jwt> activeSessionValidator = token -> {
			UUID accountId = parseUuid(token.getSubject());
			UUID sessionId = parseUuid(token.getClaimAsString("sid"));
			if (accountId == null || sessionId == null) {
				return failure("Token subject or session identifier is invalid");
			}
			return authSessionRepository.existsActiveSession(
					sessionId, accountId, UserAccountEntity.Status.ACTIVE, Instant.now())
							? OAuth2TokenValidatorResult.success()
							: failure("Token session is inactive");
		};
		decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
				issuerAndTimeValidator, audienceValidator, keyIdValidator, activeSessionValidator));
		return decoder;
	}

	private static RSAPublicKey loadPublicKey(Resource resource) {
		try (InputStream input = resource.getInputStream()) {
			String pem = new String(input.readAllBytes(), java.nio.charset.StandardCharsets.US_ASCII)
					.replaceAll("-----BEGIN (RSA )?PUBLIC KEY-----", "")
					.replaceAll("-----END (RSA )?PUBLIC KEY-----", "")
					.replaceAll("\\s", "");
			byte[] encoded = Base64.getDecoder().decode(pem);
			return (RSAPublicKey) KeyFactory.getInstance("RSA")
					.generatePublic(new X509EncodedKeySpec(encoded));
		} catch (IOException | GeneralSecurityException | IllegalArgumentException exception) {
			throw new IllegalStateException(
					"Could not load a valid RSA public key from " + resource.getDescription(), exception);
		}
	}

	private static UUID parseUuid(String value) {
		try {
			return value == null ? null : UUID.fromString(value);
		} catch (IllegalArgumentException exception) {
			return null;
		}
	}

	private static OAuth2TokenValidatorResult failure(String description) {
		return OAuth2TokenValidatorResult.failure(
				new OAuth2Error("invalid_token", description, null));
	}
}
