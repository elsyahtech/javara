package com.elsyah.tech.javara.core.filter;

import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.web.filter.OncePerRequestFilter;

import com.elsyah.tech.javara.core.config.JavaraProperties;

public final class RequestIdFilter extends OncePerRequestFilter {
	public static final String REQUEST_ID_ATTRIBUTE = RequestIdFilter.class.getName() + ".requestId";
	public static final String MDC_KEY = "requestId";

	private static final Pattern VALID_REQUEST_ID = Pattern.compile("[A-Za-z0-9._-]{1,128}");

	private final JavaraProperties.RequestId properties;

	public RequestIdFilter(JavaraProperties.RequestId properties) {
		this.properties = properties;
	}

	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		return !properties.enabled();
	}

	@Override
	protected boolean shouldNotFilterAsyncDispatch() {
		return false;
	}

	@Override
	protected boolean shouldNotFilterErrorDispatch() {
		return false;
	}

	@Override
	protected void doFilterInternal(
			HttpServletRequest request,
			HttpServletResponse response,
			FilterChain filterChain) throws ServletException, IOException {
		String requestId = requestId(request);
		request.setAttribute(REQUEST_ID_ATTRIBUTE, requestId);
		response.setHeader(properties.headerName(), requestId);
		withRequestId(requestId, () -> filterChain.doFilter(request, response));
	}

	@Override
	protected void doFilterNestedErrorDispatch(
			HttpServletRequest request,
			HttpServletResponse response,
			FilterChain filterChain) throws ServletException, IOException {
		Object requestAttribute = request.getAttribute(REQUEST_ID_ATTRIBUTE);
		String requestId = requestAttribute instanceof String value && isValid(value)
				? value
				: requestId(request);
		request.setAttribute(REQUEST_ID_ATTRIBUTE, requestId);
		response.setHeader(properties.headerName(), requestId);
		withRequestId(requestId, () -> filterChain.doFilter(request, response));
	}

	private String requestId(HttpServletRequest request) {
		Object existing = request.getAttribute(REQUEST_ID_ATTRIBUTE);
		if (existing instanceof String value && isValid(value)) {
			return value;
		}
		String supplied = request.getHeader(properties.headerName());
		return isValid(supplied) ? supplied : UUID.randomUUID().toString();
	}

	private static boolean isValid(String value) {
		return value != null && VALID_REQUEST_ID.matcher(value).matches();
	}

	private static void withRequestId(String requestId, FilterAction action)
			throws ServletException, IOException {
		String previous = MDC.get(MDC_KEY);
		MDC.put(MDC_KEY, requestId);
		try {
			action.run();
		} finally {
			if (previous == null) {
				MDC.remove(MDC_KEY);
			} else {
				MDC.put(MDC_KEY, previous);
			}
		}
	}

	@FunctionalInterface
	private interface FilterAction {
		void run() throws ServletException, IOException;
	}
}
