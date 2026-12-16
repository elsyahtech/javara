package com.elsyah.tech.javara.repository.core.identity;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.elsyah.tech.javara.entity.core.identity.ExternalIdentityEntity;

public interface ExternalIdentityRepository extends JpaRepository<ExternalIdentityEntity, UUID> {
}
