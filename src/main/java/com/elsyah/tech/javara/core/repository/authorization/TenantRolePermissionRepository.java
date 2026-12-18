package com.elsyah.tech.javara.core.repository.authorization;

import org.springframework.data.jpa.repository.JpaRepository;

import com.elsyah.tech.javara.core.entity.authorization.TenantRolePermissionEntity;

public interface TenantRolePermissionRepository
		extends JpaRepository<TenantRolePermissionEntity, TenantRolePermissionEntity.Id> {
}
