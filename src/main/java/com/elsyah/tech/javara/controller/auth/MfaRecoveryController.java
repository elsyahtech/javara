package com.elsyah.tech.javara.controller.auth;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.elsyah.tech.javara.middleware.config.ApplicationIdentityProperties;
import com.elsyah.tech.javara.service.auth.MfaRecoveryService;

@RestController
@RequestMapping("/api/v1/auth/mfa/recovery")
@ConditionalOnProperty(
        prefix = "app.features",
        name = "auth-api",
        havingValue = "true",
        matchIfMissing = true)
public class MfaRecoveryController {
    private static final String INVALID_LINK = "Invalid or expired MFA recovery link";

    private final MfaRecoveryService mfaRecoveryService;
    private final ApplicationIdentityProperties applicationIdentity;

    public MfaRecoveryController(
            MfaRecoveryService mfaRecoveryService,
            ApplicationIdentityProperties applicationIdentity) {
        this.mfaRecoveryService = mfaRecoveryService;
        this.applicationIdentity = applicationIdentity;
    }

    @GetMapping
    public ResponseEntity<String> recoveryPage(@RequestParam("token") String token) {
        if (token == null || !token.matches("[A-Za-z0-9_-]{43}")) {
            return page(HttpStatus.BAD_REQUEST, INVALID_LINK, null);
        }
        return page(HttpStatus.OK, "Confirm MFA recovery", token);
    }

    @PostMapping(consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    public ResponseEntity<String> completeRecovery(@RequestParam("token") String token) {
        var result = mfaRecoveryService.completeEmailRecovery(token);
        if (result.isError()) {
            return page(HttpStatus.BAD_REQUEST, INVALID_LINK, null);
        }
        return page(
                HttpStatus.OK,
                "MFA recovery complete. Sign in and enroll an MFA method.",
                null);
    }

    private ResponseEntity<String> page(HttpStatus status, String message, String token) {
        String title = org.springframework.web.util.HtmlUtils.htmlEscape(applicationIdentity.name());
        String escapedMessage = org.springframework.web.util.HtmlUtils.htmlEscape(message);
        String action = token == null ? "" : """
                <form method="post" action="/api/v1/auth/mfa/recovery">
                <input type="hidden" name="token" value="%s">
                <button type="submit">Reset MFA factors</button></form>
                """.formatted(org.springframework.web.util.HtmlUtils.htmlEscape(token));
        String body = """
                <!doctype html>
                <html lang="en"><head><meta charset="utf-8">
                <meta name="referrer" content="no-referrer">
                <title>%s MFA recovery</title></head>
                <body><main><h1>%s</h1><p>%s</p>%s</main></body></html>
                """.formatted(title, title, escapedMessage, action);
        return ResponseEntity.status(status)
                .contentType(MediaType.TEXT_HTML)
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .header("Referrer-Policy", "no-referrer")
                .header(
                        "Content-Security-Policy",
                        "default-src 'none'; form-action 'self'; style-src 'unsafe-inline'")
                .body(body);
    }
}
