package com.elsyah.tech.javara.response.auth;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.elsyah.tech.javara.response.user.UserResponse;

/**
 * AuthTokenResponse is a record that represents the response for authentication tokens.
 *
 * @author Elmansyah
 * @version 1.0.0
 * @since: 2026-11-29
 * @contact: https://www.linkedin.com/in/elmansyah
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record AuthTokenResponse(
        String accessToken,
        String refreshToken,
        String tokenType,
        Long expiresIn,
        UserResponse user,
        MfaChallengeResponse mfaChallenge) {
    public AuthTokenResponse(
            String accessToken,
            String refreshToken,
            String tokenType,
            Long expiresIn,
            UserResponse user) {
        this(accessToken, refreshToken, tokenType, expiresIn, user, null);
    }
}
