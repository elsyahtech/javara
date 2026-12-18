package com.elsyah.tech.javara.core.config;

import java.nio.charset.StandardCharsets;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Duration;
import java.time.ZoneId;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("app")
public record JavaraProperties(
		@NotBlank String name,
		@NotBlank String timeZone,
		@Valid Branding branding,
		@Valid Features features,
		@Valid Tenancy tenancy,
		@Valid EmailSettings email,
		@Valid Web web,
		@Valid Server server,
		@Valid Security security,
		@Valid IdentityProvider idp) {

	public JavaraProperties {
		name = name == null ? "JAVARA" : name;
		timeZone = timeZone == null ? "UTC" : timeZone;
		branding = branding == null ? new Branding("JAVARA") : branding;
		features = features == null ? new Features(true, true, true) : features;
		tenancy = tenancy == null ? new Tenancy(TenancyMode.SINGLE) : tenancy;
		email = email == null
				? new EmailSettings(Duration.ofHours(24), "http://localhost:8080", null)
				: email;
		web = web == null ? Web.defaults() : web;
		server = server == null ? Server.defaults() : server;
		security = security == null ? Security.defaults() : security;
		idp = idp == null ? new IdentityProvider(false, List.of()) : idp;
	}

	@AssertTrue(message = "app.time-zone must be a valid IANA timezone")
	public boolean isTimeZoneValid() {
		return timeZone != null && ZoneId.getAvailableZoneIds().contains(timeZone);
	}

	public record Branding(String poweredBy) {
		public Branding {
			poweredBy = poweredBy == null ? "JAVARA" : poweredBy;
		}
	}

	public record Features(boolean authApi, boolean resourceServer, boolean rateLimiting) {
	}

	public record Tenancy(@NotNull TenancyMode mode) {
		public Tenancy {
			mode = mode == null ? TenancyMode.SINGLE : mode;
		}
	}

	public enum TenancyMode {
		SINGLE,
		SHARED
	}

	public record EmailSettings(
			@NotNull Duration verificationTokenTtl,
			@NotBlank String publicBaseUrl,
			@Valid Smtp smtp) {
		public EmailSettings {
			verificationTokenTtl = verificationTokenTtl == null
					? Duration.ofHours(24)
					: verificationTokenTtl;
			publicBaseUrl = publicBaseUrl == null ? "http://localhost:8080" : publicBaseUrl;
			smtp = smtp == null ? Smtp.defaults() : smtp;
		}

		@AssertTrue(message = "SMTP host, valid port, username, password, and sender are required")
		public boolean isSmtpConfigurationValid() {
			return smtp.isCompleteConfigurationValid();
		}
	}

	public record Smtp(
			String host,
			@Min(1) @Max(65535) int port,
			String username,
			String password,
			String sender,
			boolean starttlsEnabled,
			@NotNull Duration connectionTimeout,
			@NotNull Duration readTimeout,
			@NotNull Duration writeTimeout) {
		public Smtp {
			connectionTimeout = connectionTimeout == null ? Duration.ofSeconds(5) : connectionTimeout;
			readTimeout = readTimeout == null ? Duration.ofSeconds(5) : readTimeout;
			writeTimeout = writeTimeout == null ? Duration.ofSeconds(5) : writeTimeout;
		}

		@Override
		public String toString() {
			return "Smtp[host=" + host + ", port=" + port + ", username=" + username
					+ ", password=[REDACTED], sender=" + sender + ", starttlsEnabled=" + starttlsEnabled
					+ ", connectionTimeout=" + connectionTimeout + ", readTimeout=" + readTimeout
					+ ", writeTimeout=" + writeTimeout + "]";
		}

		public boolean isCompleteConfigurationValid() {
			return host != null
					&& host.matches("^[A-Za-z0-9.-]+$")
					&& port >= 1
					&& port <= 65535
					&& username != null
					&& !username.isBlank()
					&& password != null
					&& !password.isBlank()
					&& sender != null
					&& sender.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
		}

		@AssertTrue(message = "SMTP timeouts must be positive")
		public boolean isTimeoutConfigurationValid() {
			return connectionTimeout.isPositive() && readTimeout.isPositive() && writeTimeout.isPositive();
		}

		public static Smtp defaults() {
			return new Smtp("", 587, "", "", null, true,
					Duration.ofSeconds(5), Duration.ofSeconds(5), Duration.ofSeconds(5));
		}
	}

	public record Web(@Valid Cors cors, @Valid RequestId requestId) {
		public Web {
			cors = cors == null ? Cors.defaults() : cors;
			requestId = requestId == null ? new RequestId(true, "X-Request-ID") : requestId;
		}

		public static Web defaults() {
			return new Web(Cors.defaults(), new RequestId(true, "X-Request-ID"));
		}
	}

	public record Cors(
			boolean enabled,
			List<String> allowedOrigins,
			List<String> allowedMethods,
			List<String> allowedHeaders,
			List<String> exposedHeaders,
			boolean allowCredentials,
			@NotNull @Min(0) Long maxAgeSeconds) {
		private static final List<String> DEFAULT_ALLOWED_METHODS =
				List.of("GET", "HEAD", "POST", "PUT", "PATCH", "DELETE", "OPTIONS");
		private static final List<String> DEFAULT_ALLOWED_HEADERS =
				List.of("Authorization", "Content-Type", "X-Request-ID", "X-Tenant-Key", "X-XSRF-TOKEN");
		private static final List<String> DEFAULT_EXPOSED_HEADERS =
				List.of("X-Request-ID", "Retry-After");

		public Cors {
			allowedOrigins = allowedOrigins == null ? List.of() : List.copyOf(allowedOrigins);
			allowedMethods = allowedMethods == null
					? DEFAULT_ALLOWED_METHODS
					: List.copyOf(allowedMethods);
			allowedHeaders = allowedHeaders == null ? DEFAULT_ALLOWED_HEADERS : List.copyOf(allowedHeaders);
			exposedHeaders = exposedHeaders == null ? DEFAULT_EXPOSED_HEADERS : List.copyOf(exposedHeaders);
			maxAgeSeconds = maxAgeSeconds == null ? 300L : maxAgeSeconds;
		}

		public static Cors defaults() {
			return new Cors(false, List.of(), DEFAULT_ALLOWED_METHODS, DEFAULT_ALLOWED_HEADERS,
					DEFAULT_EXPOSED_HEADERS, false, 300L);
		}

		@AssertTrue(message = "CORS credentials cannot be enabled with a wildcard origin")
		public boolean isCredentialsOriginValid() {
			return !allowCredentials || !allowedOrigins.contains("*");
		}

		@AssertTrue(message = "At least one explicit CORS origin is required when CORS is enabled")
		public boolean isEnabledConfigurationValid() {
			return !enabled || !allowedOrigins.isEmpty() && !allowedOrigins.contains("*");
		}
	}

	public record RequestId(boolean enabled, @NotBlank String headerName) {
		private static final String HTTP_TOKEN_PATTERN = "[!#$%&'*+.^_`|~0-9A-Za-z-]+";

		public RequestId {
			headerName = headerName == null ? "X-Request-ID" : headerName;
		}

		@AssertTrue(message = "Request ID header name must be a valid HTTP token")
		public boolean isHeaderNameValid() {
			return headerName != null && headerName.matches(HTTP_TOKEN_PATTERN);
		}
	}

	public record Server(
			List<String> trustedProxies,
			@Valid ServerTimeouts timeouts,
			@Valid ServerLimits limits) {
		public Server {
			trustedProxies = trustedProxies == null ? List.of() : List.copyOf(trustedProxies);
			timeouts = timeouts == null ? new ServerTimeouts(
					Duration.ofSeconds(10), Duration.ofSeconds(30), Duration.ofSeconds(60)) : timeouts;
			limits = limits == null ? new ServerLimits(
					DataSize.ofKilobytes(8),
					DataSize.ofMegabytes(10),
					DataSize.ofMegabytes(10)) : limits;
		}

		public static Server defaults() {
			return new Server(List.of(),
					new ServerTimeouts(Duration.ofSeconds(10), Duration.ofSeconds(30), Duration.ofSeconds(60)),
					new ServerLimits(DataSize.ofKilobytes(8),
							DataSize.ofMegabytes(10),
							DataSize.ofMegabytes(10)));
		}

		@AssertTrue(message = "Trusted proxy entries must be valid IP addresses or CIDR ranges")
		public boolean isTrustedProxyConfigurationValid() {
			return trustedProxies.stream().allMatch(Server::isValidIpRange);
		}

		private static boolean isValidIpRange(String value) {
			if (value == null || value.isBlank()) {
				return false;
			}
			String[] parts = value.split("/", 2);
			String address = parts[0];
			boolean ipv4 = address.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}");
			boolean ipv6 = address.matches("(?i)[0-9a-f:.]+") && address.contains(":");
			if (!ipv4 && !ipv6) {
				return false;
			}
			try {
				byte[] addressBytes = InetAddress.getByName(address).getAddress();
				int prefix = addressBytes.length * 8;
				if (parts.length == 2) {
					if (!parts[1].matches("[0-9]{1,3}")) {
						return false;
					}
					prefix = Integer.parseInt(parts[1]);
				}
				return prefix >= 0 && prefix <= addressBytes.length * 8;
			} catch (UnknownHostException | NumberFormatException exception) {
				return false;
			}
		}
	}

	public record ServerTimeouts(
			@NotNull Duration connection,
			@NotNull Duration readIdle,
			@NotNull Duration keepAlive) {
		@AssertTrue(message = "Server timeouts must be positive")
		public boolean isTimeoutConfigurationValid() {
			return (connection == null || connection.isPositive())
					&& (readIdle == null || readIdle.isPositive())
					&& (keepAlive == null || keepAlive.isPositive());
		}
	}

	public record ServerLimits(
			@NotNull DataSize maxRequestHeaderSize,
			@NotNull DataSize maxRequestBodySize,
			@NotNull DataSize maxUploadSize) {
		@AssertTrue(message = "Server request limits must be positive")
		public boolean isLimitConfigurationValid() {
			return (maxRequestHeaderSize == null || maxRequestHeaderSize.toBytes() > 0)
					&& (maxRequestBodySize == null || maxRequestBodySize.toBytes() > 0)
					&& (maxUploadSize == null || maxUploadSize.toBytes() > 0);
		}
	}

	public record Security(
			@Valid Jwt jwt,
			@Valid Mfa mfa,
			@Valid PasswordPolicy passwordPolicy,
			@Valid PasswordHashing password,
			@Valid BootstrapAdmin bootstrapAdmin,
			@Valid SessionPolicy session,
			@Valid RolePolicy roles,
			@Valid ActivityEvents activityEvents,
			@Valid AuthorizationCache authorizationCache,
			@Valid ServiceAuth serviceAuth,
			@Valid SecurityHeaders headers) {
		public Security {
			jwt = jwt == null ? Jwt.defaults() : jwt;
			mfa = mfa == null ? Mfa.defaults() : mfa;
			passwordPolicy = passwordPolicy == null ? new PasswordPolicy(true, false, "", "") : passwordPolicy;
			password = password == null ? PasswordHashing.defaults() : password;
			bootstrapAdmin = bootstrapAdmin == null ? new BootstrapAdmin(false, "", "") : bootstrapAdmin;
			session = session == null ? SessionPolicy.defaults() : session;
			roles = roles == null ? new RolePolicy(RoleDeletionMode.SOFT) : roles;
			activityEvents = activityEvents == null ? new ActivityEvents(Duration.ofDays(365)) : activityEvents;
			authorizationCache = authorizationCache == null
					? new AuthorizationCache(true, Duration.ofSeconds(60)) : authorizationCache;
			serviceAuth = serviceAuth == null ? new ServiceAuth(false, false) : serviceAuth;
			headers = headers == null ? new SecurityHeaders(true) : headers;
		}

		public static Security defaults() {
			return new Security(Jwt.defaults(), Mfa.defaults(), new PasswordPolicy(true, false, "", ""),
					PasswordHashing.defaults(), new BootstrapAdmin(false, "", ""), SessionPolicy.defaults(),
					new RolePolicy(RoleDeletionMode.SOFT), new ActivityEvents(Duration.ofDays(365)),
					new AuthorizationCache(true, Duration.ofSeconds(60)),
					new ServiceAuth(false, false), new SecurityHeaders(true));
		}

		@AssertTrue(message = "BCrypt passwords must not exceed 72 UTF-8 bytes")
		public boolean isBootstrapAdminPasswordValidForHashingAlgorithm() {
			return !bootstrapAdmin.enabled()
					|| bootstrapAdmin.password() == null
					|| password.algorithm() != PasswordHashAlgorithm.BCRYPT
					|| bootstrapAdmin.password().getBytes(StandardCharsets.UTF_8).length <= 72;
		}
	}

	public enum JwtAlgorithm {
		RS256
	}

	public enum PasswordHashAlgorithm {
		BCRYPT,
		ARGON2
	}

	public record PasswordHashing(@NotNull PasswordHashAlgorithm algorithm) {
		public PasswordHashing {
			algorithm = algorithm == null ? PasswordHashAlgorithm.BCRYPT : algorithm;
		}

		public static PasswordHashing defaults() {
			return new PasswordHashing(PasswordHashAlgorithm.BCRYPT);
		}
	}

	public enum JwtTransport {
		BEARER,
		COOKIE
	}

	public record Jwt(
			@NotNull JwtAlgorithm algorithm,
			@NotBlank String issuer,
			@NotBlank String audience,
			String signingKey,
			String internalHmacKey,
			String activeKeyId,
			@NotBlank String privateKeyLocation,
			@NotBlank String publicKeyLocation,
			@NotNull Duration accessTokenTtl,
			@NotNull Duration refreshTokenTtl,
			@NotNull JwtTransport transport,
			boolean cookieSecure,
			@NotBlank String cookieSameSite,
			@NotBlank String accessCookieName,
			@NotBlank String refreshCookieName) {
		public Jwt {
			algorithm = algorithm == null ? JwtAlgorithm.RS256 : algorithm;
			issuer = issuer == null ? "http://localhost:8080" : issuer;
			audience = audience == null ? "javara-api" : audience;
			signingKey = signingKey == null ? "" : signingKey;
			internalHmacKey = internalHmacKey == null ? "" : internalHmacKey;
			activeKeyId = activeKeyId == null ? "" : activeKeyId;
			privateKeyLocation = privateKeyLocation == null
					? "file:./config/keys/javara-jwt-private.pem" : privateKeyLocation;
			publicKeyLocation = publicKeyLocation == null
					? "file:./config/keys/javara-jwt-public.pem" : publicKeyLocation;
			accessTokenTtl = accessTokenTtl == null ? Duration.ofMinutes(15) : accessTokenTtl;
			refreshTokenTtl = refreshTokenTtl == null ? Duration.ofDays(30) : refreshTokenTtl;
			transport = transport == null ? JwtTransport.BEARER : transport;
			cookieSameSite = cookieSameSite == null ? "Strict" : cookieSameSite;
			accessCookieName = accessCookieName == null ? "ACCESS_TOKEN" : accessCookieName;
			refreshCookieName = refreshCookieName == null ? "REFRESH_TOKEN" : refreshCookieName;
		}

		public static Jwt defaults() {
			return new Jwt(JwtAlgorithm.RS256, "http://localhost:8080", "javara-api", "", "", "",
					"file:./config/keys/javara-jwt-private.pem",
					"file:./config/keys/javara-jwt-public.pem",
					Duration.ofMinutes(15), Duration.ofDays(30), JwtTransport.BEARER, true,
					"Strict", "ACCESS_TOKEN", "REFRESH_TOKEN");
		}

		@AssertTrue(message = "JWT token lifetimes must be positive and refresh lifetime must exceed access lifetime")
		public boolean isLifetimeConfigurationValid() {
			return accessTokenTtl.isPositive()
					&& refreshTokenTtl.compareTo(accessTokenTtl) > 0;
		}

		@AssertTrue(message = "JWT cookies with SameSite=None require cookieSecure=true")
		public boolean isCookieSecurityValid() {
			return transport != JwtTransport.COOKIE
					|| cookieSameSite == null
					|| !cookieSameSite.equalsIgnoreCase("None")
					|| cookieSecure;
		}

		@Override
		public String toString() {
			return "Jwt[algorithm=" + algorithm + ", issuer=" + issuer + ", audience=" + audience
					+ ", signingKey=[REDACTED], internalHmacKey=[REDACTED], activeKeyId=" + activeKeyId
					+ ", privateKeyLocation=" + privateKeyLocation + ", publicKeyLocation=" + publicKeyLocation
					+ ", accessTokenTtl=" + accessTokenTtl + ", refreshTokenTtl=" + refreshTokenTtl
					+ ", transport=" + transport + ", cookieSecure=" + cookieSecure
					+ ", cookieSameSite=" + cookieSameSite + ", accessCookieName=" + accessCookieName
					+ ", refreshCookieName=" + refreshCookieName + "]";
		}
	}

	public enum MfaProfile {
		STANDARD,
		PHISHING_RESISTANT
	}

	public enum MfaMethod {
		EMAIL_OTP,
		WEBAUTHN
	}

	public enum MfaRecoveryMode {
		DISABLED,
		ADMIN_ASSISTED,
		EMAIL_LINK,
		BOTH
	}

	public record Mfa(
			boolean enabled,
			boolean required,
			@NotNull MfaProfile profile,
			@NotNull MfaMethod defaultMethod,
			List<MfaMethod> allowedMethods,
			@NotNull Duration challengeTtl,
			@Min(1) int maxAttempts,
			@NotBlank String relyingPartyId,
			List<String> allowedOrigins,
			@NotNull MfaRecoveryMode recoveryMode) {
		public Mfa {
			profile = profile == null ? MfaProfile.STANDARD : profile;
			defaultMethod = defaultMethod == null ? MfaMethod.EMAIL_OTP : defaultMethod;
			allowedMethods = allowedMethods == null ? List.of(MfaMethod.EMAIL_OTP, MfaMethod.WEBAUTHN)
					: List.copyOf(allowedMethods);
			challengeTtl = challengeTtl == null ? Duration.ofMinutes(5) : challengeTtl;
			maxAttempts = maxAttempts == 0 ? 5 : maxAttempts;
			relyingPartyId = relyingPartyId == null ? "localhost" : relyingPartyId;
			allowedOrigins = allowedOrigins == null ? List.of("http://localhost:8080")
					: List.copyOf(allowedOrigins);
			recoveryMode = recoveryMode == null ? MfaRecoveryMode.DISABLED : recoveryMode;
		}

		public static Mfa defaults() {
			return new Mfa(false, false, MfaProfile.STANDARD, MfaMethod.EMAIL_OTP,
					List.of(MfaMethod.EMAIL_OTP, MfaMethod.WEBAUTHN),
					Duration.ofMinutes(5), 5, "localhost", List.of("http://localhost:8080"),
					MfaRecoveryMode.DISABLED);
		}

		@AssertTrue(message = "Enabled MFA must allow its configured default method")
		public boolean isEnabledConfigurationValid() {
			return !enabled || !allowedMethods.isEmpty() && allowedMethods.contains(defaultMethod);
		}

		@AssertTrue(message = "MFA cannot be required when it is disabled")
		public boolean isRequiredConfigurationValid() {
			return !required || enabled;
		}
	}

	public record PasswordPolicy(
			boolean enabled,
			boolean sampleData,
			String commonPasswordsFile,
			String breachedPasswordHashesFile) {
	}

	public record BootstrapAdmin(boolean enabled, String email, String password) {
		@AssertTrue(message = "Bootstrap Admin email must be valid and password must contain at least 12 characters")
		public boolean isCredentialsValid() {
			return !enabled || email != null && email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")
					&& password != null && password.length() >= 12;
		}

		@Override
		public String toString() {
			return "BootstrapAdmin[enabled=" + enabled + ", email=" + email + ", password=[REDACTED]]";
		}
	}

	public record SessionPolicy(
			boolean idleTimeoutEnabled,
			@NotNull Duration idleTimeout,
			boolean absoluteLifetimeEnabled,
			@NotNull Duration absoluteLifetime,
			@Min(1) @Max(100) int maxConcurrentSessions) {
		public SessionPolicy {
			idleTimeout = idleTimeout == null ? Duration.ofDays(7) : idleTimeout;
			absoluteLifetime = absoluteLifetime == null ? Duration.ofDays(30) : absoluteLifetime;
			maxConcurrentSessions = maxConcurrentSessions == 0 ? 5 : maxConcurrentSessions;
		}

		public static SessionPolicy defaults() {
			return new SessionPolicy(true, Duration.ofDays(7), true, Duration.ofDays(30), 5);
		}

		@AssertTrue(message = "Enabled session absolute lifetime must exceed enabled idle timeout")
		public boolean isLifetimeConfigurationValid() {
			return !idleTimeoutEnabled || !absoluteLifetimeEnabled
					|| absoluteLifetime.compareTo(idleTimeout) > 0;
		}
	}

	public record RolePolicy(@NotNull RoleDeletionMode deletionMode) {
		public RolePolicy {
			deletionMode = deletionMode == null ? RoleDeletionMode.SOFT : deletionMode;
		}
	}

	public record ActivityEvents(@NotNull Duration retention) {
		@AssertTrue(message = "Activity event retention must be positive")
		public boolean isRetentionValid() {
			return retention == null || retention.isPositive();
		}
	}

	public record AuthorizationCache(boolean enabled, @NotNull Duration ttl) {
		@AssertTrue(message = "Authorization cache TTL must be positive")
		public boolean isTtlValid() {
			return ttl == null || ttl.isPositive();
		}
	}

	public enum RoleDeletionMode {
		SOFT,
		HARD
	}

	public record ServiceAuth(boolean enabled, boolean writeScopeEnabled) {
	}

	public record SecurityHeaders(boolean enabled) {
	}

	public record IdentityProvider(boolean enabled, List<@Valid Provider> providers) {
		public IdentityProvider {
			providers = providers == null ? List.of() : List.copyOf(providers);
		}
	}

	public record Provider(@NotBlank String name, @NotBlank String issuer, @NotBlank String clientId) {
	}
}
