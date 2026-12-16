package com.elsyah.tech.javara.repository.core.tenancy;

import org.springframework.data.jpa.repository.JpaRepository;

import com.elsyah.tech.javara.entity.core.tenancy.TenantMembershipEntity;

public interface TenantMembershipRepository extends JpaRepository<TenantMembershipEntity, TenantMembershipEntity.Id> {
}
