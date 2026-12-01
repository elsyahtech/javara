package com.elsyah.tech.javara.controller.tenancy;

import jakarta.validation.Valid;

import java.util.UUID;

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
import com.elsyah.tech.javara.middleware.feature.IdentityManagementCondition;
import com.elsyah.tech.javara.request.tenancy.AcceptExternalIdpInvitationRequest;
import com.elsyah.tech.javara.request.tenancy.ExternalIdpInvitationRequest;
import com.elsyah.tech.javara.request.tenancy.ExternalIdpRecoveryInvitationRequest;
import com.elsyah.tech.javara.response.common.ApiResponse;
import com.elsyah.tech.javara.response.tenancy.ExternalIdpRecoveryInvitationResponse;
import com.elsyah.tech.javara.response.tenancy.TenantInvitationAcceptanceResponse;
import com.elsyah.tech.javara.response.tenancy.TenantInvitationResponse;
import com.elsyah.tech.javara.service.tenancy.ExternalIdpInvitationService;

/**
 * ExternalIdpInvitationController is a REST controller that handles external identity provider invitation management.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-30
 * @contact: https://www.linkedin.com/in/elmansyah
 */
@RestController
@RequestMapping("/api/v1/external/invitations")
@ConditionalOnProperty(
        prefix = "app.security.external-idp",
        name = "enabled",
        havingValue = "true")
@org.springframework.context.annotation.Conditional(IdentityManagementCondition.class)
public class ExternalIdpInvitationController {
    private final ExternalIdpInvitationService invitationService;

    public ExternalIdpInvitationController(ExternalIdpInvitationService invitationService) {
        this.invitationService = invitationService;
    }

    @PostMapping
    @PreAuthorize("hasAuthority('users:manage')")
    public ApiResponse<TenantInvitationResponse> create(
            @Valid @RequestBody ExternalIdpInvitationRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success(
                HttpStatus.CREATED,
                "External identity invitation created and emailed",
                invitationService.create(request, actorUserId(jwt)));
    }

    @PostMapping("/recovery")
    @PreAuthorize("hasAuthority('users:manage')")
    public ApiResponse<ExternalIdpRecoveryInvitationResponse> createRecovery(
            @Valid @RequestBody ExternalIdpRecoveryInvitationRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success(
                HttpStatus.CREATED,
                "External identity recovery invitation created and emailed",
                invitationService.createRecoveryInvitation(
                        request.userId(), request.issuerUri(), actorUserId(jwt)));
    }

    @PostMapping("/accept")
    public ApiResponse<TenantInvitationAcceptanceResponse> accept(
            @Valid @RequestBody AcceptExternalIdpInvitationRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success(
                HttpStatus.OK,
                "Invitation accepted; external identity linked",
                invitationService.accept(request.token(), jwt));
    }

    private static UUID actorUserId(Jwt jwt) {
        String principalId = jwt == null ? null : jwt.getClaimAsString("javara_user_id");
        if (principalId == null && jwt != null) {
            principalId = jwt.getSubject();
        }
        try {
            return UUID.fromString(principalId);
        } catch (IllegalArgumentException | NullPointerException exception) {
            throw new ApiException("User authentication is required", HttpStatus.UNAUTHORIZED);
        }
    }
}
