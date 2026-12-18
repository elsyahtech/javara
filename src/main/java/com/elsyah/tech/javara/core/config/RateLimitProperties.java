package com.elsyah.tech.javara.core.config;

import java.time.Duration;
import java.util.List;
import java.util.Objects;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.util.pattern.PathPatternParser;

@Validated
@ConfigurationProperties("app.security.rate-limits")
public record RateLimitProperties(
		List<Endpoint> endpoints, int maxIdentityBodyBytes, String keyHmacSecret) {
	private static final List<Endpoint> DEFAULT_ENDPOINTS = List.of();

	public RateLimitProperties {
		endpoints = endpoints == null ? DEFAULT_ENDPOINTS : List.copyOf(endpoints);
		maxIdentityBodyBytes = maxIdentityBodyBytes == 0 ? 65536 : maxIdentityBodyBytes;
		keyHmacSecret = keyHmacSecret == null ? "" : keyHmacSecret;
		validate(endpoints, maxIdentityBodyBytes);
	}

	public static RateLimitProperties defaults() {
		return new RateLimitProperties(DEFAULT_ENDPOINTS, 65536, "");
	}

	public static Endpoint defaultLoginEndpoint() {
		return new Endpoint("account-login", "POST", "/api/v1/account/login", 10,
				Duration.ofMinutes(1), List.of(KeyDimension.IP, KeyDimension.IDENTITY),
				"body.email", List.of(Normalization.TRIM, Normalization.LOWERCASE));
	}

	@Override
	public String toString() {
		return "RateLimitProperties[endpoints=" + endpoints
				+ ", maxIdentityBodyBytes=" + maxIdentityBodyBytes
				+ ", keyHmacSecret=[REDACTED]]";
	}

	private static void validate(List<Endpoint> endpoints, int maxIdentityBodyBytes) {
		if (maxIdentityBodyBytes < 1 || maxIdentityBodyBytes > 1048576) {
			throw new IllegalArgumentException("Rate-limit identity body size must be between 1 and 1048576 bytes");
		}
		long distinctIds = endpoints.stream().map(Endpoint::id).distinct().count();
		if (distinctIds != endpoints.size()) {
			throw new IllegalArgumentException("Rate-limit endpoint ids must be unique");
		}
		endpoints.forEach(Endpoint::validate);
	}

	public record Endpoint(
			String id,
			String method,
			String path,
			int maxRequests,
			Duration window,
			List<KeyDimension> keys,
			String identitySource,
			List<Normalization> identityNormalization) {
		public Endpoint {
			keys = keys == null ? List.of() : List.copyOf(keys);
			identityNormalization = identityNormalization == null
					? List.of() : List.copyOf(identityNormalization);
		}

		private void validate() {
			if (id == null || !id.matches("[A-Za-z0-9._-]{1,64}")) {
				throw new IllegalArgumentException("Rate-limit endpoint id must be a safe identifier");
			}
			if (method == null || !method.matches("[A-Z]{3,10}")) {
				throw new IllegalArgumentException("Rate-limit endpoint method must be uppercase HTTP method");
			}
			if (path == null || !path.startsWith("/") || path.contains("//")) {
				throw new IllegalArgumentException("Rate-limit endpoint path must be an absolute application path");
			}
			PathPatternParser.defaultInstance.parse(path);
			if (maxRequests < 1 || maxRequests > 1000) {
				throw new IllegalArgumentException("Rate-limit max-requests must be between 1 and 1000");
			}
			if (window == null || window.isNegative() || window.isZero()
					|| window.compareTo(Duration.ofDays(1)) > 0) {
				throw new IllegalArgumentException("Rate-limit window must be positive and no longer than 1 day");
			}
			if (keys.isEmpty() || keys.stream().anyMatch(Objects::isNull)) {
				throw new IllegalArgumentException("Rate-limit endpoint must have at least one key dimension");
			}
			if (!keys.contains(KeyDimension.IP)) {
				throw new IllegalArgumentException("Rate-limit endpoint must include an IP key dimension");
			}
			if (keys.contains(KeyDimension.PRINCIPAL)) {
				throw new IllegalArgumentException("Principal rate-limit dimensions are not yet supported pre-auth");
			}
			if (keys.contains(KeyDimension.IDENTITY) && !"body.email".equals(identitySource)) {
				throw new IllegalArgumentException("Identity rate limits currently require identity-source body.email");
			}
			if (!keys.contains(KeyDimension.IDENTITY) && identitySource != null && !identitySource.isBlank()) {
				throw new IllegalArgumentException("identity-source requires the IDENTITY key dimension");
			}
		}
	}

	public enum KeyDimension {
		IP,
		IDENTITY,
		PRINCIPAL
	}

	public enum Normalization {
		TRIM,
		LOWERCASE
	}
}
