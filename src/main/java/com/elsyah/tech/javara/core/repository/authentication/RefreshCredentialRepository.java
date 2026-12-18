package com.elsyah.tech.javara.core.repository.authentication;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.elsyah.tech.javara.core.entity.authentication.RefreshCredentialEntity;

public interface RefreshCredentialRepository extends JpaRepository<RefreshCredentialEntity, UUID> {
}
