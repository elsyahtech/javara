package com.elsyah.tech.javara.repository.core.authorization;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.elsyah.tech.javara.entity.core.authorization.PlatformAdministratorEntity;

public interface PlatformAdministratorRepository extends JpaRepository<PlatformAdministratorEntity, UUID> {
}
