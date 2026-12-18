package com.elsyah.tech.javara.core.filter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import com.elsyah.tech.javara.core.config.JavaraProperties;
import com.elsyah.tech.javara.core.config.RateLimitProperties;
import com.elsyah.tech.javara.core.filter.RateLimitFilter;
import com.elsyah.tech.javara.core.service.security.RateLimitCounter;

import tools.jackson.databind.ObjectMapper;

class RateLimitFilterTests {

	private static final String LOGIN_BODY = """
			{"email":"  Alice@Example.test  ","password":"never-log-this"}
			""";

	@Test
	void appliesSeparateIpAndNormalizedIdentityBucketsAndReplaysBody() throws Exception {
		Map<String, Integer> counts = new HashMap<>();
		List<String> consumedKeys = new ArrayList<>();
		RateLimitCounter counter = (key, limit, window) -> {
			consumedKeys.add(key);
			int count = counts.merge(key, 1, Integer::sum);
			return new RateLimitCounter.Decision(count <= limit, 60);
		};
		RateLimitFilter filter = filter(counter, defaultLoginPolicy(), List.of());
		MockHttpServletRequest request = loginRequest("192.0.2.10", LOGIN_BODY);
		MockHttpServletResponse response = new MockHttpServletResponse();
		AtomicBoolean downstreamCalled = new AtomicBoolean();

		filter.doFilter(request, response, (wrappedRequest, servletResponse) -> {
			downstreamCalled.set(true);
			assertEquals(LOGIN_BODY.trim(), new String(
					wrappedRequest.getInputStream().readAllBytes(),
					java.nio.charset.StandardCharsets.UTF_8).trim());
		});

		assertTrue(downstreamCalled.get());
		assertEquals(2, consumedKeys.size());
		assertFalse(consumedKeys.stream().anyMatch(key ->
				key.contains("192.0.2.10") || key.toLowerCase().contains("alice@example.test")));
		assertEquals(HttpStatus.OK.value(), response.getStatus());
	}

	@Test
	void rejectsWhenEitherIndependentBucketExceedsItsLimit() throws Exception {
		RateLimitProperties properties = new RateLimitProperties(List.of(
				new RateLimitProperties.Endpoint(
						"account-login", "POST", "/api/v1/account/login", 1,
						Duration.ofMinutes(1),
						List.of(RateLimitProperties.KeyDimension.IP, RateLimitProperties.KeyDimension.IDENTITY),
						"body.email",
						List.of(RateLimitProperties.Normalization.TRIM, RateLimitProperties.Normalization.LOWERCASE))),
				65536, "");
		RateLimitCounter counter = mock(RateLimitCounter.class);
		when(counter.consume(anyString(), eq(1), any()))
				.thenReturn(new RateLimitCounter.Decision(true, 0))
				.thenReturn(new RateLimitCounter.Decision(false, 37));
		RateLimitFilter filter = filter(counter, properties, List.of());
		MockHttpServletResponse response = new MockHttpServletResponse();

		filter.doFilter(loginRequest("192.0.2.10", LOGIN_BODY), response, (request, servletResponse) -> {
			throw new AssertionError("Request should have been rejected");
		});

		assertEquals(HttpStatus.TOO_MANY_REQUESTS.value(), response.getStatus());
		assertEquals("37", response.getHeader("Retry-After"));
		assertEquals("RATE_LIMITED", errorCode(response));
	}

	@Test
	void failsClosedWhenRedisBackendIsUnavailable() throws Exception {
		RateLimitCounter counter = (key, maxRequests, window) -> {
			throw new DataAccessResourceFailureException("redis unavailable");
		};
		RateLimitFilter filter = filter(counter, defaultLoginPolicy(), List.of());
		MockHttpServletResponse response = new MockHttpServletResponse();

		filter.doFilter(loginRequest("192.0.2.10", LOGIN_BODY), response, (request, servletResponse) -> {
			throw new AssertionError("Request should have been rejected");
		});

		assertEquals(HttpStatus.SERVICE_UNAVAILABLE.value(), response.getStatus());
		assertEquals("RATE_LIMITER_UNAVAILABLE", errorCode(response));
	}

	@Test
	void ignoresForwardedAddressFromUntrustedRemotePeer() throws Exception {
		List<String> keys = new ArrayList<>();
		RateLimitCounter counter = (key, maxRequests, window) -> {
			keys.add(key);
			return new RateLimitCounter.Decision(true, 0);
		};
		RateLimitFilter filter = filter(counter, defaultLoginPolicy(), List.of("10.0.0.0/8"));
		MockHttpServletRequest request = loginRequest("192.0.2.10", LOGIN_BODY);
		request.addHeader("X-Forwarded-For", "203.0.113.99");

		filter.doFilter(request, new MockHttpServletResponse(), (wrappedRequest, response) -> {
		});
		request = loginRequest("192.0.2.10", LOGIN_BODY);
		request.addHeader("X-Forwarded-For", "198.51.100.99");
		filter.doFilter(request, new MockHttpServletResponse(), (wrappedRequest, response) -> {
		});

		assertEquals(keys.get(0), keys.get(2));
	}

	@Test
	void rejectsOversizedIdentityRequestBody() throws Exception {
		RateLimitProperties defaults = defaultLoginPolicy();
		RateLimitProperties properties = new RateLimitProperties(defaults.endpoints(), 8, "");
		RateLimitCounter counter = (key, maxRequests, window) ->
				new RateLimitCounter.Decision(true, 0);
		RateLimitFilter filter = filter(counter, properties, List.of());
		MockHttpServletResponse response = new MockHttpServletResponse();

		filter.doFilter(loginRequest("192.0.2.10", LOGIN_BODY), response, (request, servletResponse) -> {
			throw new AssertionError("Oversized body should be rejected");
		});

		assertEquals(HttpStatus.PAYLOAD_TOO_LARGE.value(), response.getStatus());
		assertEquals("REQUEST_BODY_TOO_LARGE", errorCode(response));
	}

	private static RateLimitFilter filter(
			RateLimitCounter counter, RateLimitProperties properties, List<String> trustedProxies) {
		JavaraProperties.Server server = new JavaraProperties.Server(trustedProxies, null, null);
		RateLimitProperties withKey = new RateLimitProperties(
				properties.endpoints(), properties.maxIdentityBodyBytes(),
				"rate-limit-test-secret-with-at-least-32-bytes");
		return new RateLimitFilter(counter, new ObjectMapper(), withKey, server, true);
	}

	private static RateLimitProperties defaultLoginPolicy() {
		return new RateLimitProperties(
				List.of(RateLimitProperties.defaultLoginEndpoint()), 65536,
				"rate-limit-test-secret-with-at-least-32-bytes");
	}

	private static MockHttpServletRequest loginRequest(String remoteAddress, String body) {
		MockHttpServletRequest request = new MockHttpServletRequest();
		request.setMethod("POST");
		request.setRequestURI("/api/v1/account/login");
		request.setRemoteAddr(remoteAddress);
		request.setContentType("application/json");
		request.setContent(body.getBytes(java.nio.charset.StandardCharsets.UTF_8));
		return request;
	}

	private static String errorCode(MockHttpServletResponse response) throws IOException {
		return new ObjectMapper().readTree(response.getContentAsByteArray()).get("error").asString();
	}
}
