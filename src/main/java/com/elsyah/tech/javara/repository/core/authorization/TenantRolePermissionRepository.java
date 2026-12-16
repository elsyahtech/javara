package com.elsyah.tech.javara.repository.core.authorization;

import org.springframework.data.jpa.repository.JpaRepository;

import com.elsyah.tech.javara.entity.core.authorization.TenantRolePermissionEntity;

public interface TenantRolePermissionRepository
		extends JpaRepository<TenantRolePermissionEntity, TenantRolePermissionEntity.Id> {
}
