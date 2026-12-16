package com.elsyah.tech.javara.repository.core.authorization;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.elsyah.tech.javara.entity.core.authorization.TenantRoleEntity;

public interface TenantRoleRepository extends JpaRepository<TenantRoleEntity, UUID> {
}
