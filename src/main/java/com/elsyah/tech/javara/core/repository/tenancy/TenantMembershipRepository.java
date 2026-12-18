package com.elsyah.tech.javara.core.repository.tenancy;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.elsyah.tech.javara.core.entity.tenancy.TenantMembershipEntity;
import com.elsyah.tech.javara.core.entity.tenancy.TenantMembershipEntity.Status;

public interface TenantMembershipRepository extends JpaRepository<TenantMembershipEntity, TenantMembershipEntity.Id> {

	@Query("""
			select case when count(m) > 0 then true else false end
			from TenantMembershipEntity m
			where m.id.accountId = :accountId
				and m.id.tenantId = :tenantId
				and m.status = com.elsyah.tech.javara.core.entity.tenancy.TenantMembershipEntity.Status.ACTIVE
			""")
	boolean existsActiveMembership(
			@Param("accountId") UUID accountId, @Param("tenantId") UUID tenantId);

	@Query("""
			select case when count(m) > 0 then true else false end
			from TenantMembershipEntity m
			where m.id.accountId = :resourceId
				and m.id.tenantId = :tenantId
				and m.status = :status
				and m.account.status = com.elsyah.tech.javara.core.entity.identity.UserAccountEntity.Status.ACTIVE
				and m.account.deletedAt is null
				and m.tenant.status = com.elsyah.tech.javara.core.entity.tenancy.TenantEntity.Status.ACTIVE
			""")
	boolean existsActiveMembershipResourceInTenant(
			@Param("resourceId") UUID resourceId,
			@Param("tenantId") UUID tenantId,
			@Param("status") Status status);
}
