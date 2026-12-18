package com.elsyah.tech.javara.core.repository.installation;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.elsyah.tech.javara.core.entity.installation.InstallationSettingEntity;

public interface InstallationSettingRepository extends JpaRepository<InstallationSettingEntity, UUID> {
}
