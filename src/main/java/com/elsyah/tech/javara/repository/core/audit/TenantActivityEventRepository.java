package com.elsyah.tech.javara.repository.core.audit;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.elsyah.tech.javara.entity.core.audit.TenantActivityEventEntity;

public interface TenantActivityEventRepository extends JpaRepository<TenantActivityEventEntity, UUID> {
}
