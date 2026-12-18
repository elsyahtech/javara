package com.elsyah.tech.javara.core.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.List;
import java.util.Set;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import com.elsyah.tech.javara.core.config.JavaraProperties;

class JavaraPropertiesValidationTest {

	private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

	@Test
	void reportsNotNullViolationsForMissingNestedValuesWithoutThrowing() {
		assertNotNullViolation(
				new JavaraProperties.ServerTimeouts(null, null, null),
				"connection");
		assertNotNullViolation(
				new JavaraProperties.ServerLimits(null, null, null),
				"maxRequestHeaderSize");
		assertNotNullViolation(
				new JavaraProperties.ActivityEvents(null),
				"retention");
		assertNotNullViolation(
				new JavaraProperties.AuthorizationCache(true, null),
				"ttl");
	}

	@Test
	void validatesIdentityProviderEntries() {
		JavaraProperties.IdentityProvider identityProvider = new JavaraProperties.IdentityProvider(
				true,
				List.of(new JavaraProperties.Provider("", "", "")));

		Set<ConstraintViolation<JavaraProperties.IdentityProvider>> violations =
				validator.validate(identityProvider);
		assertTrue(violations.stream().anyMatch(violation ->
				violation.getPropertyPath().toString().equals("providers[0].name")
						&& violation.getMessage().equals("must not be blank")),
				() -> "Expected nested provider validation, got " + violations);
	}

	@Test
	void partialCorsConfigurationUsesTheSameDefaultsAsCorsDefaults() {
		JavaraProperties.Cors defaults = JavaraProperties.Cors.defaults();
		JavaraProperties.Cors partial = new JavaraProperties.Cors(
				true, List.of("https://client.example.test"), null, null, null, false, null);

		assertEquals(defaults.allowedMethods(), partial.allowedMethods());
		assertEquals(defaults.allowedHeaders(), partial.allowedHeaders());
		assertEquals(defaults.exposedHeaders(), partial.exposedHeaders());
		assertEquals(300L, partial.maxAgeSeconds());
		assertEquals(0L, new JavaraProperties.Cors(false, List.of(), null, null, null, false, 0L)
				.maxAgeSeconds());
	}

	@Test
	void secretBearingRecordsRedactSecretsFromToString() {
		String smtpPassword = "smtp-secret";
		String signingKey = "jwt-signing-secret";
		String hmacKey = "jwt-hmac-secret";
		String bootstrapPassword = "bootstrap-secret";

		JavaraProperties.Smtp smtp = new JavaraProperties.Smtp(
				"smtp.example.test", 587, "javara", smtpPassword, "no-reply@example.test",
				true, Duration.ofSeconds(5), Duration.ofSeconds(5), Duration.ofSeconds(5));
		JavaraProperties.Jwt jwt = jwt(
				JavaraProperties.JwtTransport.BEARER, true, "Strict", signingKey, hmacKey);
		JavaraProperties.BootstrapAdmin bootstrapAdmin =
				new JavaraProperties.BootstrapAdmin(true, "admin@example.test", bootstrapPassword);

		String loggedProperties = smtp + " " + jwt + " " + bootstrapAdmin;
		assertFalse(loggedProperties.contains(smtpPassword));
		assertFalse(loggedProperties.contains(signingKey));
		assertFalse(loggedProperties.contains(hmacKey));
		assertFalse(loggedProperties.contains(bootstrapPassword));
	}

	@Test
	void timezoneValidationAcceptsIanaIdsAndRejectsFixedOffsets() {
		assertTrue(properties("UTC").isTimeZoneValid());
		assertFalse(properties("+07:00").isTimeZoneValid());
		assertFalse(properties("GMT+7").isTimeZoneValid());
	}

	@Test
	void explicitZeroSmtpPortIsNotReplacedByTheDefaultPort() {
		JavaraProperties.Smtp smtp = new JavaraProperties.Smtp(
				"smtp.example.test", 0, "javara", "smtp-secret", "no-reply@example.test",
				true, Duration.ofSeconds(5), Duration.ofSeconds(5), Duration.ofSeconds(5));

		assertEquals(0, smtp.port());
		assertTrue(validator.validate(smtp).stream().anyMatch(violation ->
				violation.getPropertyPath().toString().equals("port")));
	}

	@Test
	void bootstrapPasswordLimitDependsOnSelectedHashAlgorithm() {
		String atBcryptByteLimit = "é".repeat(36);
		String overBcryptByteLimit = "é".repeat(37);

		assertTrue(validator.validate(securityWithPasswordAlgorithm(
				JavaraProperties.PasswordHashAlgorithm.BCRYPT, atBcryptByteLimit)).isEmpty());
		assertFalse(validator.validate(securityWithPasswordAlgorithm(
				JavaraProperties.PasswordHashAlgorithm.BCRYPT, overBcryptByteLimit)).isEmpty());
		assertTrue(validator.validate(securityWithPasswordAlgorithm(
				JavaraProperties.PasswordHashAlgorithm.ARGON2, overBcryptByteLimit)).isEmpty());
	}

	@Test
	void requiredMfaMustAlsoBeEnabled() {
		JavaraProperties.Mfa defaults = JavaraProperties.Mfa.defaults();
		JavaraProperties.Mfa mfa = new JavaraProperties.Mfa(
				false, true, defaults.profile(), defaults.defaultMethod(), defaults.allowedMethods(),
				defaults.challengeTtl(), defaults.maxAttempts(), defaults.relyingPartyId(),
				defaults.allowedOrigins(), defaults.recoveryMode());

		assertTrue(validator.validate(mfa).stream().anyMatch(violation ->
				violation.getPropertyPath().toString().equals("requiredConfigurationValid")));
	}

	@Test
	void insecureCookieConfigurationRejectsSameSiteNone() {
		JavaraProperties.Jwt insecure = jwt(
				JavaraProperties.JwtTransport.COOKIE, false, "None", "", "");
		JavaraProperties.Jwt secure = jwt(
				JavaraProperties.JwtTransport.COOKIE, true, "None", "", "");

		assertTrue(validator.validate(insecure).stream().anyMatch(violation ->
				violation.getPropertyPath().toString().equals("cookieSecurityValid")));
		assertTrue(validator.validate(secure).isEmpty());
	}

	@Test
	void requestIdHeaderNameMustBeAValidHttpToken() {
		JavaraProperties.RequestId invalid = new JavaraProperties.RequestId(true, "X-Request-ID\r\n");

		assertTrue(validator.validate(invalid).stream().anyMatch(violation ->
				violation.getPropertyPath().toString().equals("headerNameValid")));
		assertTrue(validator.validate(new JavaraProperties.RequestId(true, "X-Request-ID")).isEmpty());
	}

	@Test
	void trustedProxyEntriesMustBeNumericAddressesOrValidCidrRanges() {
		JavaraProperties.Server trustedProxy = new JavaraProperties.Server(
				List.of("10.0.0.0/8", "2001:db8::/32"), null, null);
		JavaraProperties.Server hostname = new JavaraProperties.Server(
				List.of("proxy.example.test"), null, null);
		JavaraProperties.Server invalidPrefix = new JavaraProperties.Server(
				List.of("192.0.2.0/40"), null, null);

		assertTrue(validator.validate(trustedProxy).stream().noneMatch(violation ->
				violation.getPropertyPath().toString().equals("trustedProxyConfigurationValid")));
		assertTrue(validator.validate(hostname).stream().anyMatch(violation ->
				violation.getPropertyPath().toString().equals("trustedProxyConfigurationValid")));
		assertTrue(validator.validate(invalidPrefix).stream().anyMatch(violation ->
				violation.getPropertyPath().toString().equals("trustedProxyConfigurationValid")));
	}

	private JavaraProperties properties(String timeZone) {
		return new JavaraProperties("JAVARA", timeZone, null, null, null, null, null, null, null, null);
	}

	private JavaraProperties.Security securityWithPasswordAlgorithm(
			JavaraProperties.PasswordHashAlgorithm algorithm,
			String password) {
		JavaraProperties.Security defaults = JavaraProperties.Security.defaults();
		return new JavaraProperties.Security(
				defaults.jwt(),
				defaults.mfa(),
				defaults.passwordPolicy(),
				new JavaraProperties.PasswordHashing(algorithm),
				new JavaraProperties.BootstrapAdmin(true, "admin@example.test", password),
				defaults.session(),
				defaults.roles(),
				defaults.activityEvents(),
				defaults.authorizationCache(),
				defaults.serviceAuth(),
				defaults.headers());
	}

	private JavaraProperties.Jwt jwt(
			JavaraProperties.JwtTransport transport,
			boolean cookieSecure,
			String cookieSameSite,
			String signingKey,
			String internalHmacKey) {
		return new JavaraProperties.Jwt(
				JavaraProperties.JwtAlgorithm.RS256,
				"https://issuer.example.test",
				"javara-api",
				signingKey,
				internalHmacKey,
				"key-1",
				"file:./config/keys/private.pem",
				"file:./config/keys/public.pem",
				Duration.ofMinutes(15),
				Duration.ofDays(30),
				transport,
				cookieSecure,
				cookieSameSite,
				"ACCESS_TOKEN",
				"REFRESH_TOKEN");
	}

	private <T> void assertNotNullViolation(T value, String property) {
		Set<ConstraintViolation<T>> violations = validator.validate(value);
		assertTrue(violations.stream().anyMatch(violation ->
				violation.getPropertyPath().toString().equals(property)
						&& violation.getMessage().equals("must not be null")),
				() -> "Expected @NotNull violation for " + property + ", got " + violations);
	}
}
