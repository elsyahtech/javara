package com.elsyah.tech.javara.controller.user;

import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.elsyah.tech.javara.request.auth.AdminMfaRecoveryRequest;
import com.elsyah.tech.javara.response.common.ApiResponse;
import com.elsyah.tech.javara.service.auth.MfaRecoveryService;
import com.elsyah.tech.javara.service.common.ServiceResult;

@RestController
@RequestMapping("/api/v1/admin/users")
@ConditionalOnProperty(
        prefix = "app.features",
        name = "auth-api",
        havingValue = "true",
        matchIfMissing = true)
public class AdminMfaRecoveryController {
    private final MfaRecoveryService mfaRecoveryService;

    public AdminMfaRecoveryController(MfaRecoveryService mfaRecoveryService) {
        this.mfaRecoveryService = mfaRecoveryService;
    }

    @PostMapping("/{userId}/security/mfa/force-reset")
    @PreAuthorize("hasAuthority('mfa-recovery:manage')")
    public ResponseEntity<ApiResponse<Void>> resetMfaAfterSupportVerification(
            @AuthenticationPrincipal Jwt principal,
            @PathVariable UUID userId,
            @Valid @RequestBody AdminMfaRecoveryRequest request) {
        ServiceResult<Void> result = mfaRecoveryService.adminReset(
                UUID.fromString(principal.getSubject()),
                userId,
                request.currentPassword(),
                request.supportCaseReference());
        return response(result);
    }

    @PostMapping("/{userId}/security/mfa/recovery/authorize")
    @PreAuthorize("hasAuthority('mfa-recovery:manage')")
    public ResponseEntity<ApiResponse<Void>> authorizeMfaEmailRecovery(
            @AuthenticationPrincipal Jwt principal,
            @PathVariable UUID userId,
            @Valid @RequestBody AdminMfaRecoveryRequest request) {
        ServiceResult<Void> result = mfaRecoveryService.authorizeEmailRecovery(
                UUID.fromString(principal.getSubject()),
                userId,
                request.currentPassword(),
                request.supportCaseReference());
        return response(result);
    }

    private static ResponseEntity<ApiResponse<Void>> response(ServiceResult<Void> result) {
        if (result.isError()) {
            return ResponseEntity.status(result.status())
                    .body(ApiResponse.failure(result.status(), result.message()));
        }
        return ResponseEntity.status(result.status())
                .body(ApiResponse.success(result.status(), result.message(), null));
    }
}
