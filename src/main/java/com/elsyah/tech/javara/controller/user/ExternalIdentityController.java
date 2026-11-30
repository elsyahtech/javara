package com.elsyah.tech.javara.controller.user;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.elsyah.tech.javara.exception.ApiException;
import com.elsyah.tech.javara.middleware.feature.IdentityManagementCondition;
import com.elsyah.tech.javara.request.user.ExternalIdentityLinkRequest;
import com.elsyah.tech.javara.request.user.ExternalIdentityProvisionRequest;
import com.elsyah.tech.javara.response.common.ApiResponse;
import com.elsyah.tech.javara.response.user.ExternalIdentityLinkResponse;
import com.elsyah.tech.javara.service.user.ExternalIdentityService;

/**
 * ExternalIdentityController is a REST controller that handles external identity management.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-30
 * @contact: https://www.linkedin.com/in/elmansyah
 */
@RestController
@RequestMapping("/api/v1/external-identities")
@ConditionalOnProperty(
        prefix = "app.security.external-idp",
        name = "enabled",
        havingValue = "true")
@org.springframework.context.annotation.Conditional(IdentityManagementCondition.class)
public class ExternalIdentityController {
    private final ExternalIdentityService externalIdentityService;

    public ExternalIdentityController(ExternalIdentityService externalIdentityService) {
        this.externalIdentityService = externalIdentityService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('users:manage')")
    public ApiResponse<List<ExternalIdentityLinkResponse>> list(
            @RequestParam UUID userId) {
        return ApiResponse.success(
                HttpStatus.OK,
                "External identity links retrieved",
                externalIdentityService.listForUser(userId));
    }

    @PostMapping("/provision")
    @PreAuthorize("hasAuthority('users:manage')")
    public ApiResponse<UUID> provision(
            @Valid @RequestBody ExternalIdentityProvisionRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        UUID userId = externalIdentityService.provision(
                request.issuerUri(),
                request.subject(),
                request.email(),
                request.roleKeys(),
                actorUserId(jwt));
        return ApiResponse.success(
                HttpStatus.CREATED,
                "External identity provisioned",
                userId);
    }

    @PostMapping("/link")
    @PreAuthorize("hasAuthority('users:manage')")
    public ApiResponse<String> link(
            @Valid @RequestBody ExternalIdentityLinkRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        externalIdentityService.link(
                request.userId(),
                request.issuerUri(),
                request.subject(),
                actorUserId(jwt));
        return ApiResponse.success(
                HttpStatus.OK,
                "External identity linked",
                "Identity linked to the selected local user");
    }

    @DeleteMapping("/{identityId}")
    @PreAuthorize("hasAuthority('users:manage')")
    public ApiResponse<String> revoke(
            @PathVariable UUID identityId,
            @AuthenticationPrincipal Jwt jwt) {
        externalIdentityService.revoke(identityId, actorUserId(jwt));
        return ApiResponse.success(
                HttpStatus.OK,
                "External identity revoked",
                "Identity link revoked");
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
