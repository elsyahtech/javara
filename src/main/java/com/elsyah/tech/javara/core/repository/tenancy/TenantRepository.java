package com.elsyah.tech.javara.core.repository.tenancy;

import java.util.UUID;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.elsyah.tech.javara.core.entity.tenancy.TenantEntity;

public interface TenantRepository extends JpaRepository<TenantEntity, UUID> {
	List<TenantEntity> findAllByStatus(TenantEntity.Status status);

	Optional<TenantEntity> findByTenantKeyAndStatus(String tenantKey, TenantEntity.Status status);
}
