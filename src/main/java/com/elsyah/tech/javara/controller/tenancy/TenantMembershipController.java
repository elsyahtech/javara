package com.elsyah.tech.javara.controller.tenancy;

import java.util.List;
import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.elsyah.tech.javara.exception.ApiException;
import com.elsyah.tech.javara.response.common.ApiResponse;
import com.elsyah.tech.javara.response.user.RoleAuditEventResponse;
import com.elsyah.tech.javara.service.tenancy.TenantMembershipService;
import com.elsyah.tech.javara.service.user.RoleAuditService;
import com.elsyah.tech.javara.service.user.RoleAuditService.AuditPage;

@RestController
@RequestMapping("/api/v1/admin/tenant")
@ConditionalOnProperty(
        prefix = "app.features",
        name = "auth-api",
        havingValue = "true",
        matchIfMissing = true)
public class TenantMembershipController {
    private final TenantMembershipService membershipService;
    private final RoleAuditService roleAuditService;

    public TenantMembershipController(
            TenantMembershipService membershipService, RoleAuditService roleAuditService) {
        this.membershipService = membershipService;
        this.roleAuditService = roleAuditService;
    }

    @DeleteMapping("/members/{userId:[0-9a-fA-F-]+}")
    @PreAuthorize("hasAuthority('users:manage')")
    public ApiResponse<String> suspend(
            @PathVariable UUID userId,
            @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success(
                HttpStatus.OK,
                "Tenant membership suspended",
                membershipService.suspend(userId, actorUserId(jwt)));
    }

    @PostMapping("/members/{userId:[0-9a-fA-F-]+}/reactivate")
    @PreAuthorize("hasAuthority('users:manage')")
    public ApiResponse<String> reactivate(
            @PathVariable UUID userId,
            @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success(
                HttpStatus.OK,
                "Tenant membership reactivated",
                membershipService.reactivate(userId, actorUserId(jwt)));
    }

    @GetMapping("/membership-audit")
    @PreAuthorize("hasAuthority('users:manage')")
    public ApiResponse<List<RoleAuditEventResponse>> findMembershipEvents(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size) {
        if (page < 0) {
            throw new ApiException("Page must be zero or greater", HttpStatus.BAD_REQUEST);
        }
        if (size < 1 || size > 100) {
            throw new ApiException("Page size must be between 1 and 100", HttpStatus.BAD_REQUEST);
        }
        AuditPage auditPage = roleAuditService.findMembershipEvents(page, size);
        return ApiResponse.success(
                        HttpStatus.OK,
                        "Tenant membership audit events retrieved successfully",
                        auditPage.events())
                .withField("count", auditPage.events().size())
                .withField("page", auditPage.page())
                .withField("size", auditPage.size())
                .withField("totalElements", auditPage.totalElements())
                .withField("totalPages", auditPage.totalPages())
                .withField("hasNext", auditPage.hasNext())
                .withField("hasPrevious", auditPage.hasPrevious());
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
