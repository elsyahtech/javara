package com.elsyah.tech.javara.controller.user;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.context.annotation.Conditional;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.elsyah.tech.javara.exception.ApiException;
import com.elsyah.tech.javara.middleware.feature.IdentityManagementCondition;
import com.elsyah.tech.javara.request.user.RoleRequest;
import com.elsyah.tech.javara.request.user.UserRoleAssignmentRequest;
import com.elsyah.tech.javara.response.common.ApiResponse;
import com.elsyah.tech.javara.response.user.RoleResponse;
import com.elsyah.tech.javara.service.user.UserRoleService;

/**
 * UserRoleController is a REST controller that handles user role management operations.
 *
 * @author Elmansyah
 * @version 1.0.0
 * @since 2026-11-18
 * @contact https://www.linkedin.com/in/elmansyah
 */
@RestController
@RequestMapping("/api/v1")
@Conditional(IdentityManagementCondition.class)
public class UserRoleController {
    private final UserRoleService userRoleService;

    public UserRoleController(UserRoleService userRoleService) {
        this.userRoleService = userRoleService;
    }

    @GetMapping("/roles")
    @PreAuthorize("hasAuthority('platform:roles:manage')")
    public ApiResponse<List<RoleResponse>> findAllRoles() {
        return ApiResponse.success(
                HttpStatus.OK,
                "Roles retrieved successfully",
                userRoleService.findAllRoles());
    }

    @GetMapping("/roles/permissions")
    @PreAuthorize("hasAuthority('platform:roles:manage')")
    public ApiResponse<List<String>> findAllPermissions() {
        return ApiResponse.success(
                HttpStatus.OK,
                "Permissions retrieved successfully",
                userRoleService.findAllPermissions());
    }

    @PostMapping("/roles")
    @PreAuthorize("hasAuthority('platform:roles:manage')")
    public ResponseEntity<ApiResponse<RoleResponse>> createRole(
            @Valid @RequestBody RoleRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        RoleResponse role = userRoleService.createRole(request, actorUserId(jwt));
        return ResponseEntity.status(HttpStatus.CREATED).body(
                ApiResponse.success(HttpStatus.CREATED, "Role created successfully", role));
    }

    @PutMapping("/roles/{roleKey}")
    @PreAuthorize("hasAuthority('platform:roles:manage')")
    public ApiResponse<RoleResponse> updateRole(
            @PathVariable String roleKey,
            @Valid @RequestBody RoleRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        if (!roleKey.equals(request.key())) {
            throw new ApiException(
                    "Role key cannot be changed",
                    HttpStatus.BAD_REQUEST);
        }
        return ApiResponse.success(
                HttpStatus.OK,
                "Role updated successfully",
                userRoleService.updateRole(roleKey, request, actorUserId(jwt)));
    }

    @DeleteMapping("/roles/{roleKey}")
    @PreAuthorize("hasAuthority('platform:roles:manage')")
    public ApiResponse<Void> deleteRole(
            @PathVariable String roleKey,
            @AuthenticationPrincipal Jwt jwt) {
        userRoleService.deleteRole(roleKey, actorUserId(jwt));
        return ApiResponse.success(
                HttpStatus.OK,
                "Role deleted successfully",
                null);
    }

    @GetMapping("/users/{userId:[0-9a-fA-F-]+}/roles")
    @PreAuthorize("hasAuthority('users:read') or #p0.toString() == authentication.name")
    public ApiResponse<List<String>> findUserRoles(@PathVariable UUID userId) {
        return ApiResponse.success(
                HttpStatus.OK,
                "User roles retrieved successfully",
                userRoleService.assignedRolesForUser(userId));
    }

    @PutMapping("/users/{userId:[0-9a-fA-F-]+}/roles")
    @PreAuthorize("hasAuthority('roles:assign')")
    public ApiResponse<List<String>> replaceUserRoles(
            @PathVariable UUID userId,
            @Valid @RequestBody UserRoleAssignmentRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        UUID actorUserId = actorUserId(jwt);
        userRoleService.replaceUserRoles(userId, actorUserId, request.roles());
        return ApiResponse.success(
                HttpStatus.OK,
                "User roles updated successfully",
                userRoleService.assignedRolesForUser(userId));
    }

    private UUID actorUserId(Jwt jwt) {
        String principalId = jwt == null
                ? null
                : jwt.getClaimAsString("javara_user_id");
        if (principalId == null && jwt != null) {
            principalId = jwt.getSubject();
        }
        if (principalId == null) {
            throw new ApiException("User authentication is required", HttpStatus.UNAUTHORIZED);
        }
        try {
            return UUID.fromString(principalId);
        } catch (IllegalArgumentException exception) {
            throw new ApiException("User authentication is required", HttpStatus.UNAUTHORIZED);
        }
    }
}
