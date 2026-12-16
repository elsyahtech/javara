package com.elsyah.tech.javara.repository.core.installation;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.elsyah.tech.javara.entity.core.installation.InstallationSettingEntity;

public interface InstallationSettingRepository extends JpaRepository<InstallationSettingEntity, UUID> {
}
