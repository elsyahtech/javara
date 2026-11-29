package com.elsyah.tech.javara.response.auth;

/**
 * A response containing a CSRF token and its header name.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-29
 * @contact: https://www.linkedin.com/in/elmansyah
 */
public record CsrfTokenResponse(String token, String headerName) {}
