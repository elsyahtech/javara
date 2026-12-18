package com.elsyah.tech.javara.core.filter;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.PathContainer;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;

import com.elsyah.tech.javara.core.config.JavaraProperties;
import com.elsyah.tech.javara.core.config.RateLimitProperties;
import com.elsyah.tech.javara.core.response.ApiResponse;
import com.elsyah.tech.javara.core.service.security.RateLimitCounter;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

public final class RateLimitFilter extends OncePerRequestFilter {
	private final RateLimitCounter counter;
	private final ObjectMapper objectMapper;
	private final List<EndpointPolicy> policies;
	private final List<String> trustedProxies;
	private final int maxIdentityBodyBytes;
	private final boolean enabled;
	private final byte[] keyHmacSecret;

	public RateLimitFilter(
			RateLimitCounter counter,
			ObjectMapper objectMapper,
			RateLimitProperties properties,
			JavaraProperties.Server server,
			boolean enabled) {
		this.counter = counter;
		this.objectMapper = objectMapper;
		this.policies = properties.endpoints().stream()
				.map(EndpointPolicy::new)
				.toList();
		this.trustedProxies = server.trustedProxies();
		this.maxIdentityBodyBytes = properties.maxIdentityBodyBytes();
		this.enabled = enabled;
		this.keyHmacSecret = properties.keyHmacSecret().getBytes(StandardCharsets.UTF_8);
		if (enabled && properties.endpoints().stream().anyMatch(endpoint ->
				endpoint.keys().contains(RateLimitProperties.KeyDimension.IDENTITY))
				&& keyHmacSecret.length < 32) {
			throw new IllegalStateException(
					"app.security.rate-limits.key-hmac-secret must contain at least 32 bytes "
							+ "when identity rate-limit buckets are enabled");
		}
	}

	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		return !enabled || request.getDispatcherType() != jakarta.servlet.DispatcherType.REQUEST
				|| findPolicy(request).isEmpty();
	}

	@Override
	protected void doFilterInternal(
			HttpServletRequest request,
			HttpServletResponse response,
			FilterChain filterChain) throws ServletException, IOException {
		EndpointPolicy policy = findPolicy(request).orElseThrow();
		HttpServletRequest requestToContinue = request;
		String identity = null;
		long retryAfter;
		try {
			RateLimitCounter.Decision ipDecision = counter.consume(
					bucketKey(policy.config().id(), RateLimitProperties.KeyDimension.IP, clientIp(request)),
					policy.config().maxRequests(),
					policy.config().window());
			if (!ipDecision.allowed()) {
				writeRateLimited(response, ipDecision.retryAfterSeconds());
				return;
			}
		} catch (DataAccessException exception) {
			writeFailure(response, HttpStatus.SERVICE_UNAVAILABLE, "RATE_LIMITER_UNAVAILABLE");
			return;
		}

		if (policy.config().keys().contains(RateLimitProperties.KeyDimension.IDENTITY)) {
			Body body = readBody(request);
			if (body.tooLarge()) {
				writeFailure(response, HttpStatus.PAYLOAD_TOO_LARGE, "REQUEST_BODY_TOO_LARGE");
				return;
			}
			requestToContinue = new ReplayableRequest(request, body.bytes());
			identity = normalizedIdentity(body.bytes(), policy.config());
		}

		retryAfter = 0;
		try {
			if (identity != null) {
				RateLimitCounter.Decision identityDecision = counter.consume(
						bucketKey(policy.config().id(), RateLimitProperties.KeyDimension.IDENTITY, identity),
						policy.config().maxRequests(), policy.config().window());
				if (!identityDecision.allowed()) {
					retryAfter = identityDecision.retryAfterSeconds();
				}
			}
		} catch (DataAccessException exception) {
			writeFailure(response, HttpStatus.SERVICE_UNAVAILABLE, "RATE_LIMITER_UNAVAILABLE");
			return;
		}
		if (retryAfter > 0) {
			writeRateLimited(response, retryAfter);
			return;
		}
		filterChain.doFilter(requestToContinue, response);
	}

	private String bucketKey(
			String endpointId, RateLimitProperties.KeyDimension dimension, String value) {
		return endpointId + ":" + dimension.name().toLowerCase(Locale.ROOT) + ":" + hmac(value);
	}

	private String clientIp(HttpServletRequest request) {
		String remoteAddress = normalizeIp(request.getRemoteAddr());
		if (remoteAddress == null) {
			return "unknown";
		}
		if (!isTrustedProxy(remoteAddress)) {
			return remoteAddress;
		}
		String forwardedFor = request.getHeader("X-Forwarded-For");
		if (forwardedFor == null || forwardedFor.isBlank()) {
			return remoteAddress;
		}
		String[] forwardedAddresses = forwardedFor.split(",");
		String currentAddress = remoteAddress;
		for (int index = forwardedAddresses.length - 1; index >= 0; index--) {
			if (!isTrustedProxy(currentAddress)) {
				break;
			}
			String candidate = normalizeIp(forwardedAddresses[index].trim());
			if (candidate == null) {
				return remoteAddress;
			}
			currentAddress = candidate;
		}
		return currentAddress;
	}

	private boolean isTrustedProxy(String address) {
		return trustedProxies.stream().anyMatch(cidr -> containsAddress(cidr, address));
	}

	private static boolean containsAddress(String cidr, String address) {
		try {
			String[] parts = cidr.split("/", 2);
			if (!isIpLiteral(parts[0]) || !isIpLiteral(address)) {
				return false;
			}
			byte[] network = InetAddress.getByName(parts[0]).getAddress();
			byte[] candidate = InetAddress.getByName(address).getAddress();
			if (network.length != candidate.length) {
				return false;
			}
			int prefix = parts.length == 1 ? network.length * 8 : Integer.parseInt(parts[1]);
			if (prefix < 0 || prefix > network.length * 8) {
				return false;
			}
			int fullBytes = prefix / 8;
			int remainingBits = prefix % 8;
			for (int index = 0; index < fullBytes; index++) {
				if (network[index] != candidate[index]) {
					return false;
				}
			}
			if (remainingBits == 0) {
				return true;
			}
			int mask = 0xff << (8 - remainingBits);
			return (network[fullBytes] & mask) == (candidate[fullBytes] & mask);
		} catch (IllegalArgumentException | IOException exception) {
			return false;
		}
	}

	private static String normalizeIp(String address) {
		if (!isIpLiteral(address)) {
			return null;
		}
		try {
			return InetAddress.getByName(address).getHostAddress();
		} catch (IOException exception) {
			return null;
		}
	}

	private static boolean isIpLiteral(String address) {
		if (address == null || address.isBlank()) {
			return false;
		}
		return address.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}")
				|| address.matches("(?i)[0-9a-f:.]+") && address.contains(":");
	}

	private String normalizedIdentity(byte[] body, RateLimitProperties.Endpoint endpoint) {
		if (body.length == 0) {
			return null;
		}
		try {
			JsonNode root = objectMapper.readTree(body);
			JsonNode email = root == null ? null : root.get("email");
			if (email == null || !email.isString()) {
				return null;
			}
			String value = email.stringValue();
			for (RateLimitProperties.Normalization normalization : endpoint.identityNormalization()) {
				value = switch (normalization) {
					case TRIM -> value.trim();
					case LOWERCASE -> value.toLowerCase(Locale.ROOT);
				};
			}
			return value.isBlank() ? null : value;
		} catch (RuntimeException exception) {
			return null;
		}
	}

	private Optional<EndpointPolicy> findPolicy(HttpServletRequest request) {
		PathContainer path = PathContainer.parsePath(
				request.getRequestURI().substring(request.getContextPath().length()));
		return policies.stream().filter(policy ->
				policy.config().method().equals(request.getMethod())
						&& policy.path().matches(path)).findFirst();
	}

	private Body readBody(HttpServletRequest request) throws IOException {
		byte[] body = request.getInputStream().readNBytes(maxIdentityBodyBytes + 1);
		if (body.length > maxIdentityBodyBytes) {
			return new Body(new byte[0], true);
		}
		return new Body(body, false);
	}

	private String hmac(String value) {
		try {
			Mac mac = Mac.getInstance("HmacSHA256");
			mac.init(new SecretKeySpec(keyHmacSecret, "HmacSHA256"));
			return java.util.HexFormat.of().formatHex(mac.doFinal(value.getBytes(StandardCharsets.UTF_8)));
		} catch (GeneralSecurityException exception) {
			throw new IllegalStateException("HmacSHA256 is required by the Java runtime", exception);
		}
	}

	private void writeFailure(HttpServletResponse response, HttpStatus status, String code)
			throws IOException {
		response.setStatus(status.value());
		response.setContentType("application/json");
		response.setCharacterEncoding(StandardCharsets.UTF_8.name());
		objectMapper.writeValue(response.getOutputStream(), ApiResponse.failure(status, code));
	}

	private void writeRateLimited(HttpServletResponse response, long retryAfterSeconds)
			throws IOException {
		response.setHeader("Retry-After", Long.toString(Math.max(1, retryAfterSeconds)));
		writeFailure(response, HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMITED");
	}

	private record EndpointPolicy(RateLimitProperties.Endpoint config, PathPattern path) {
		private EndpointPolicy(RateLimitProperties.Endpoint config) {
			this(config, PathPatternParser.defaultInstance.parse(config.path()));
		}
	}

	private record Body(byte[] bytes, boolean tooLarge) {
	}

	private static final class ReplayableRequest extends HttpServletRequestWrapper {
		private final byte[] body;

		private ReplayableRequest(HttpServletRequest request, byte[] body) {
			super(request);
			this.body = body;
		}

		@Override
		public ServletInputStream getInputStream() {
			ByteArrayInputStream input = new ByteArrayInputStream(body);
			return new ServletInputStream() {
				@Override
				public int read() {
					return input.read();
				}

				@Override
				public boolean isFinished() {
					return input.available() == 0;
				}

				@Override
				public boolean isReady() {
					return true;
				}

				@Override
				public void setReadListener(ReadListener readListener) {
					throw new UnsupportedOperationException("Asynchronous request body reads are not supported");
				}
			};
		}

		@Override
		public BufferedReader getReader() {
			String characterEncoding = getCharacterEncoding();
			return new BufferedReader(new InputStreamReader(
					getInputStream(),
					characterEncoding == null ? StandardCharsets.UTF_8 : java.nio.charset.Charset.forName(characterEncoding)));
		}
	}
}
