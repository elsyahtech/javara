package com.elsyah.tech.javara.controller.tenancy;

import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.elsyah.tech.javara.exception.ApiException;
import com.elsyah.tech.javara.request.tenancy.AcceptTenantInvitationRequest;
import com.elsyah.tech.javara.request.tenancy.TenantInvitationRequest;
import com.elsyah.tech.javara.response.common.ApiResponse;
import com.elsyah.tech.javara.response.tenancy.TenantInvitationAcceptanceResponse;
import com.elsyah.tech.javara.response.tenancy.TenantInvitationResponse;
import com.elsyah.tech.javara.service.tenancy.TenantInvitationService;

/**
 * TenantInvitationController is a REST controller that handles tenant invitation management.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-30
 * @contact: https://www.linkedin.com/in/elmansyah
 */
@RestController
@RequestMapping("/api/v1")
@ConditionalOnProperty(
        prefix = "app.features",
        name = "auth-api",
        havingValue = "true",
        matchIfMissing = true)
public class TenantInvitationController {
    private final TenantInvitationService tenantInvitationService;

    public TenantInvitationController(TenantInvitationService tenantInvitationService) {
        this.tenantInvitationService = tenantInvitationService;
    }

    @PostMapping("/admin/tenant/invitations")
    @PreAuthorize("hasAuthority('users:manage')")
    public ApiResponse<TenantInvitationResponse> invite(
            @Valid @RequestBody TenantInvitationRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success(
                HttpStatus.CREATED,
                "Tenant invitation created and emailed",
                tenantInvitationService.invite(request, actorUserId(jwt)));
    }

    @PostMapping("/auth/invitations/accept")
    public ApiResponse<TenantInvitationAcceptanceResponse> accept(
            @Valid @RequestBody AcceptTenantInvitationRequest request) {
        return ApiResponse.success(
                HttpStatus.OK,
                "Tenant invitation accepted; sign in using the tenant key",
                tenantInvitationService.accept(request.token(), request.password()));
    }

    private static UUID actorUserId(Jwt jwt) {
        if (jwt == null || jwt.getSubject() == null) {
            throw new ApiException("User authentication is required", HttpStatus.UNAUTHORIZED);
        }
        try {
            return UUID.fromString(jwt.getSubject());
        } catch (IllegalArgumentException exception) {
            throw new ApiException("User authentication is required", HttpStatus.UNAUTHORIZED);
        }
    }
}
