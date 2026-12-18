package com.elsyah.tech.javara.core.repository.authorization;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.elsyah.tech.javara.core.entity.authorization.PlatformAdministratorEntity;

public interface PlatformAdministratorRepository extends JpaRepository<PlatformAdministratorEntity, UUID> {
}
