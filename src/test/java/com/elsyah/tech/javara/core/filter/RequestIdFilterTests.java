package com.elsyah.tech.javara.core.filter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import jakarta.servlet.DispatcherType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import com.elsyah.tech.javara.core.config.JavaraProperties;
import com.elsyah.tech.javara.core.filter.RequestIdFilter;

class RequestIdFilterTests {

	private final RequestIdFilter filter =
			new RequestIdFilter(new JavaraProperties.RequestId(true, "X-Request-ID"));

	@AfterEach
	void clearMdc() {
		MDC.clear();
	}

	@Test
	void acceptsSafeRequestIdAndCleansMdcAfterRequest() throws Exception {
		MockHttpServletRequest request = new MockHttpServletRequest();
		MockHttpServletResponse response = new MockHttpServletResponse();
		request.addHeader("X-Request-ID", "client-request-123");

		filter.doFilter(request, response, (servletRequest, servletResponse) -> {
			assertEquals("client-request-123", MDC.get(RequestIdFilter.MDC_KEY));
			assertEquals("client-request-123",
					servletRequest.getAttribute(RequestIdFilter.REQUEST_ID_ATTRIBUTE));
		});

		assertEquals("client-request-123", response.getHeader("X-Request-ID"));
		assertNull(MDC.get(RequestIdFilter.MDC_KEY));
	}

	@Test
	void replacesUnsafeRequestId() throws Exception {
		MockHttpServletRequest request = new MockHttpServletRequest();
		MockHttpServletResponse response = new MockHttpServletResponse();
		request.addHeader("X-Request-ID", "invalid\r\nforged");

		filter.doFilter(request, response, (servletRequest, servletResponse) -> {
			assertNotNull(MDC.get(RequestIdFilter.MDC_KEY));
		});

		String generatedId = response.getHeader("X-Request-ID");
		assertNotNull(generatedId);
		assertEquals(generatedId, request.getAttribute(RequestIdFilter.REQUEST_ID_ATTRIBUTE));
	}

	@Test
	void nestedErrorDispatchReusesTheSameRequestId() throws Exception {
		MockHttpServletRequest request = new MockHttpServletRequest();
		MockHttpServletResponse response = new MockHttpServletResponse();
		request.setAttribute(RequestIdFilter.REQUEST_ID_ATTRIBUTE, "request-before-error");
		MDC.put(RequestIdFilter.MDC_KEY, "stale-dispatch-value");

		assertFalse(filter.shouldNotFilterErrorDispatch());
		filter.doFilterNestedErrorDispatch(request, response, (errorRequest, errorResponse) -> {
			assertEquals("request-before-error", MDC.get(RequestIdFilter.MDC_KEY));
			assertEquals("request-before-error", response.getHeader("X-Request-ID"));
		});

		assertEquals("request-before-error", response.getHeader("X-Request-ID"));
		assertEquals("stale-dispatch-value", MDC.get(RequestIdFilter.MDC_KEY));
	}

	@Test
	void asyncDispatchReusesRequestIdAndRestoresMdc() throws Exception {
		MockHttpServletRequest request = new MockHttpServletRequest();
		request.setDispatcherType(DispatcherType.ASYNC);
		request.setAttribute(RequestIdFilter.REQUEST_ID_ATTRIBUTE, "request-before-async");
		MockHttpServletResponse response = new MockHttpServletResponse();
		MDC.put(RequestIdFilter.MDC_KEY, "previous-dispatch-value");

		filter.doFilter(request, response, (asyncRequest, asyncResponse) -> {
			assertEquals("request-before-async", MDC.get(RequestIdFilter.MDC_KEY));
			assertEquals("request-before-async", response.getHeader("X-Request-ID"));
		});

		assertEquals("request-before-async", response.getHeader("X-Request-ID"));
		assertEquals("previous-dispatch-value", MDC.get(RequestIdFilter.MDC_KEY));
	}
}
