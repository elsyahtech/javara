package com.elsyah.tech.javara.controller.tenancy;

import java.util.List;

import org.springframework.context.annotation.Conditional;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.elsyah.tech.javara.exception.ApiException;
import com.elsyah.tech.javara.middleware.feature.IdentityManagementCondition;
import com.elsyah.tech.javara.response.common.ApiResponse;
import com.elsyah.tech.javara.response.user.RoleAuditEventResponse;
import com.elsyah.tech.javara.service.user.RoleAuditService;
import com.elsyah.tech.javara.service.user.RoleAuditService.AuditPage;

/**
 * PlatformRoleAuditController is a REST controller that handles platform role audit events.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-30
 * @contact: https://www.linkedin.com/in/elmansyah
 */
@RestController
@RequestMapping("/api/v1/admin/platform/role-audit")
@Conditional(IdentityManagementCondition.class)
public class PlatformRoleAuditController {
    private final RoleAuditService roleAuditService;

    public PlatformRoleAuditController(RoleAuditService roleAuditService) {
        this.roleAuditService = roleAuditService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('platform:roles:manage')")
    public ApiResponse<List<RoleAuditEventResponse>> findEvents(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size) {
        if (page < 0) {
            throw new ApiException("Page must be zero or greater", HttpStatus.BAD_REQUEST);
        }
        if (size < 1 || size > 100) {
            throw new ApiException("Page size must be between 1 and 100", HttpStatus.BAD_REQUEST);
        }

        AuditPage auditPage = roleAuditService.findPlatformRoleEvents(page, size);
        return ApiResponse.success(
                        HttpStatus.OK,
                        "Platform role audit events retrieved successfully",
                        auditPage.events())
                .withField("count", auditPage.events().size())
                .withField("page", auditPage.page())
                .withField("size", auditPage.size())
                .withField("totalElements", auditPage.totalElements())
                .withField("totalPages", auditPage.totalPages())
                .withField("hasNext", auditPage.hasNext())
                .withField("hasPrevious", auditPage.hasPrevious());
    }
}
