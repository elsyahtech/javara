package com.elsyah.tech.javara.controller.user;

import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.context.annotation.Conditional;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.elsyah.tech.javara.middleware.feature.IdentityManagementOnlyCondition;
import com.elsyah.tech.javara.projection.user.UserSelectColumn;
import com.elsyah.tech.javara.response.common.ApiResponse;
import com.elsyah.tech.javara.response.user.UserResponse;
import com.elsyah.tech.javara.response.user.UserResponseWithSelectColumn;
import com.elsyah.tech.javara.service.user.IdentityManagementUserQueryService;
import com.elsyah.tech.javara.service.user.UserRoleService;

/**
 * IdentityManagementUserController is a REST controller that handles users identity management.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-30
 * @contact: https://www.linkedin.com/in/elmansyah
 */
@RestController
@RequestMapping("/api/v1/users")
@Conditional(IdentityManagementOnlyCondition.class)
public class IdentityManagementUserController {
    private static final int MAX_PAGE_SIZE = 100;

    private final IdentityManagementUserQueryService userQueryService;
    private final UserRoleService userRoleService;

    public IdentityManagementUserController(
            IdentityManagementUserQueryService userQueryService,
            UserRoleService userRoleService) {
        this.userQueryService = userQueryService;
        this.userRoleService = userRoleService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('users:read')")
    public ResponseEntity<ApiResponse<List<UserResponseWithSelectColumn>>> findAllUsers(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size) {
        if (page < 0) {
            return ResponseEntity.badRequest()
                    .body(ApiResponse.failure(
                            HttpStatus.BAD_REQUEST,
                            "Page must be zero or greater"));
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            return ResponseEntity.badRequest()
                    .body(ApiResponse.failure(
                            HttpStatus.BAD_REQUEST,
                            "Page size must be between 1 and " + MAX_PAGE_SIZE));
        }

        Page<UserSelectColumn> usersPage =
                userQueryService.findAllUsers(PageRequest.of(page, size));
        List<UserResponseWithSelectColumn> data = usersPage.getContent().stream()
                .map(UserResponseWithSelectColumn::from)
                .toList();
        ApiResponse<List<UserResponseWithSelectColumn>> response = ApiResponse
                .success(HttpStatus.OK, "Users retrieved successfully", data)
                .withField("count", data.size())
                .withField("page", usersPage.getNumber())
                .withField("size", usersPage.getSize())
                .withField("totalElements", usersPage.getTotalElements())
                .withField("totalPages", usersPage.getTotalPages())
                .withField("hasNext", usersPage.hasNext())
                .withField("hasPrevious", usersPage.hasPrevious());

        return ResponseEntity.ok(response);
    }

    @GetMapping("/{id:[0-9a-fA-F-]+}")
    @PreAuthorize("hasAuthority('users:read') or #p0.toString() == authentication.name")
    public ResponseEntity<ApiResponse<UserResponse>> findUserById(@PathVariable UUID id) {
        return userQueryService.findUserById(id)
                .map(user -> ResponseEntity.ok(ApiResponse.success(
                        HttpStatus.OK,
                        "User found",
                        UserResponse.from(user, userRoleService.assignedRolesForUser(user.getId())))))
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(ApiResponse.failure(
                                HttpStatus.NOT_FOUND,
                                "User not found with id: " + id)));
    }
}
