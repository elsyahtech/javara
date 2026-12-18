package com.elsyah.tech.javara.core.repository.identity;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.elsyah.tech.javara.core.entity.identity.ExternalIdentityEntity;

public interface ExternalIdentityRepository extends JpaRepository<ExternalIdentityEntity, UUID> {
}
