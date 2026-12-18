package com.elsyah.tech.javara.core.repository.audit;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.elsyah.tech.javara.core.entity.audit.PlatformActivityEventEntity;

public interface PlatformActivityEventRepository extends JpaRepository<PlatformActivityEventEntity, UUID> {
}
