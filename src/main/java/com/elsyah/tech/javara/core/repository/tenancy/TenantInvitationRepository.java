package com.elsyah.tech.javara.core.repository.tenancy;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.elsyah.tech.javara.core.entity.tenancy.TenantInvitationEntity;

public interface TenantInvitationRepository extends JpaRepository<TenantInvitationEntity, UUID> {
}
