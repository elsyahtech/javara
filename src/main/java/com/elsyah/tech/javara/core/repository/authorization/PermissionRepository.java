package com.elsyah.tech.javara.core.repository.authorization;

import org.springframework.data.jpa.repository.JpaRepository;

import com.elsyah.tech.javara.core.entity.authorization.PermissionEntity;

public interface PermissionRepository extends JpaRepository<PermissionEntity, String> {
}
