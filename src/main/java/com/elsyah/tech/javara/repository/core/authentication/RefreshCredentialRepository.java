package com.elsyah.tech.javara.repository.core.authentication;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.elsyah.tech.javara.entity.core.authentication.RefreshCredentialEntity;

public interface RefreshCredentialRepository extends JpaRepository<RefreshCredentialEntity, UUID> {
}
