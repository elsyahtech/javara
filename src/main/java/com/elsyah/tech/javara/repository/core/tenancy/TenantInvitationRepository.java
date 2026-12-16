package com.elsyah.tech.javara.repository.core.tenancy;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.elsyah.tech.javara.entity.core.tenancy.TenantInvitationEntity;

public interface TenantInvitationRepository extends JpaRepository<TenantInvitationEntity, UUID> {
}
