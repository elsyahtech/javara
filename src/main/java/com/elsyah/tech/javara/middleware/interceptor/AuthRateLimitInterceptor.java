package com.elsyah.tech.javara.middleware.interceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import com.elsyah.tech.javara.middleware.ratelimit.AuthRateLimiter;
import com.elsyah.tech.javara.middleware.ratelimit.LoginRateLimitProperties;
import com.elsyah.tech.javara.middleware.ratelimit.RateLimitSettings;
import com.elsyah.tech.javara.middleware.ratelimit.RefreshRateLimitProperties;
import com.elsyah.tech.javara.middleware.ratelimit.RegisterRateLimitProperties;
import com.elsyah.tech.javara.middleware.ratelimit.SessionReauthRateLimitProperties;

/**
 * AuthRateLimitInterceptor is a handler interceptor for applying rate limiting to authentication endpoints.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-30
 * @contact: https://www.linkedin.com/in/elmansyah
 */
@Component
@ConditionalOnProperty(
        prefix = "app.features",
        name = "rate-limiting",
        havingValue = "true",
        matchIfMissing = true)
@ConditionalOnProperty(
        prefix = "app.features",
        name = "auth-api",
        havingValue = "true",
        matchIfMissing = true)
public class AuthRateLimitInterceptor implements HandlerInterceptor {
    private static final String LOGIN_PATH = "/api/v1/auth/login";
    private static final String MFA_LOGIN_OTP_PATH =
            "/api/v1/auth/mfa/login/otp/verify";
    private static final String MFA_LOGIN_PASSKEY_PATH =
            "/api/v1/auth/mfa/login/passkey/verify";
    private static final String MFA_LOGIN_PASSKEY_ENROLL_PATH =
            "/api/v1/auth/mfa/login/passkey/enroll";
    private static final String REGISTER_PATH = "/api/v1/auth/register";
    private static final String EMAIL_VERIFICATION_RESEND_PATH =
            "/api/v1/auth/email/verification/resend";
    private static final String EMAIL_VERIFICATION_PATH = "/api/v1/auth/email/verify";
    private static final String EMAIL_CHANGE_PATH = "/api/v1/auth/email/change";
    private static final String REFRESH_PATH = "/api/v1/auth/refresh";
    private static final String PASSWORD_CHANGE_PATH = "/api/v1/auth/password/change";
    private static final String MFA_MANAGEMENT_PATH_PREFIX = "/api/v1/auth/mfa/";
    private static final String PASSWORD_RESET_PATH = "/api/v1/auth/password/reset";
    private static final String PASSWORD_RESET_REQUEST_PATH =
            "/api/v1/auth/password/reset/request";
    private static final String MFA_RECOVERY_PATH = "/api/v1/auth/mfa/recovery";
    private static final String SESSION_PATH_PREFIX = "/api/v1/auth/sessions/";
    private static final String SESSION_TERMINATE_ALL_PATH =
            "/api/v1/auth/sessions/terminate-all";
    private static final String ADMIN_SESSION_PATH_PREFIX = "/api/v1/admin/users/";

    private final AuthRateLimiter rateLimiter;
    private final LoginRateLimitProperties loginProperties;
    private final RegisterRateLimitProperties registerProperties;
    private final RefreshRateLimitProperties refreshProperties;
    private final SessionReauthRateLimitProperties sessionReauthProperties;

    public AuthRateLimitInterceptor(
            AuthRateLimiter rateLimiter,
            LoginRateLimitProperties loginProperties,
            RegisterRateLimitProperties registerProperties,
            RefreshRateLimitProperties refreshProperties,
            SessionReauthRateLimitProperties sessionReauthProperties) {
        this.rateLimiter = rateLimiter;
        this.loginProperties = loginProperties;
        this.registerProperties = registerProperties;
        this.refreshProperties = refreshProperties;
        this.sessionReauthProperties = sessionReauthProperties;
    }

    @Override
    public boolean preHandle(
            HttpServletRequest request,
            HttpServletResponse response,
            Object handler) {
        if ("POST".equalsIgnoreCase(request.getMethod())) {
            String contextPath = request.getContextPath();
            String path = request.getRequestURI().substring(contextPath.length());
            RateLimitSettings settings = settingsFor(path);
            if (settings != null && settings.enabled()) {
                rateLimiter.checkAllowed(request.getRemoteAddr(), settings);
            }
        }
        return true;
    }

    private RateLimitSettings settingsFor(String path) {
        return switch (path) {
            case LOGIN_PATH, MFA_LOGIN_OTP_PATH, MFA_LOGIN_PASSKEY_PATH,
                    MFA_LOGIN_PASSKEY_ENROLL_PATH -> loginProperties;
            case REGISTER_PATH, EMAIL_VERIFICATION_RESEND_PATH, EMAIL_VERIFICATION_PATH ->
                    registerProperties;
            case PASSWORD_RESET_PATH, PASSWORD_RESET_REQUEST_PATH, MFA_RECOVERY_PATH ->
                    sessionReauthProperties;
            case REFRESH_PATH -> refreshProperties;
            case PASSWORD_CHANGE_PATH, EMAIL_CHANGE_PATH -> sessionReauthProperties;
            default -> isSessionReauthenticationPath(path)
                    || path.startsWith(MFA_MANAGEMENT_PATH_PREFIX)
                    ? sessionReauthProperties
                    : null;
        };
    }

    private static boolean isSessionReauthenticationPath(String path) {
        boolean userSessionTermination = !SESSION_TERMINATE_ALL_PATH.equals(path)
                && path.startsWith(SESSION_PATH_PREFIX)
                && path.endsWith("/terminate");
        boolean administratorSessionTermination = path.startsWith(ADMIN_SESSION_PATH_PREFIX)
                && path.endsWith("/sessions/terminate");
        boolean administratorEmailChange = path.startsWith(ADMIN_SESSION_PATH_PREFIX)
                && path.endsWith("/email/change");
        boolean administratorEmergencyPasswordReset =
                path.startsWith(ADMIN_SESSION_PATH_PREFIX)
                        && path.endsWith("/security/force-password-reset");
        boolean administratorRecoveryAuthorization =
                path.startsWith(ADMIN_SESSION_PATH_PREFIX)
                        && path.endsWith("/password/recovery/authorize");
        boolean administratorMfaForceReset =
                path.startsWith(ADMIN_SESSION_PATH_PREFIX)
                        && path.endsWith("/security/mfa/force-reset");
        boolean administratorMfaRecoveryAuthorization =
                path.startsWith(ADMIN_SESSION_PATH_PREFIX)
                        && path.endsWith("/security/mfa/recovery/authorize");
        return SESSION_TERMINATE_ALL_PATH.equals(path)
                || userSessionTermination
                || administratorSessionTermination
                || administratorEmailChange
                || administratorEmergencyPasswordReset
                || administratorRecoveryAuthorization
                || administratorMfaForceReset
                || administratorMfaRecoveryAuthorization;
    }
}