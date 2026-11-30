package com.elsyah.tech.javara.service.user;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.context.annotation.Conditional;

import com.elsyah.tech.javara.entity.user.UserEntity;
import com.elsyah.tech.javara.middleware.feature.IdentityManagementOnlyCondition;
import com.elsyah.tech.javara.middleware.tenancy.TenantScopeService;
import com.elsyah.tech.javara.projection.user.UserSelectColumn;
import com.elsyah.tech.javara.repository.user.UserRepository;

/**
 * Service for querying user information within the identity management context.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-29
 * @contact: https://www.linkedin.com/in/elmansyah
 */
@Service
@Conditional(IdentityManagementOnlyCondition.class)
public class IdentityManagementUserQueryService {
    private final UserRepository userRepository;
    private final TenantScopeService tenantScopeService;

    public IdentityManagementUserQueryService(
            UserRepository userRepository,
            TenantScopeService tenantScopeService) {
        this.userRepository = userRepository;
        this.tenantScopeService = tenantScopeService;
    }

    public Page<UserSelectColumn> findAllUsers(Pageable pageable) {
        return userRepository.findAllTenantUsersPage(
                tenantScopeService.requireTenantId(),
                pageable);
    }

    public Optional<UserEntity> findUserById(UUID userId) {
        return userRepository.findMemberById(
                userId,
                tenantScopeService.requireTenantId());
    }
}
