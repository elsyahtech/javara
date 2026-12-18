package com.elsyah.tech.javara.core.repository.authorization;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.elsyah.tech.javara.core.entity.authorization.TenantRoleEntity;

public interface TenantRoleRepository extends JpaRepository<TenantRoleEntity, UUID> {

	@Query("""
			select case when count(r) > 0 then true else false end
			from TenantRoleEntity r
			where r.roleId = :resourceId
				and r.tenant.tenantId = :tenantId
				and r.tenant.status = com.elsyah.tech.javara.core.entity.tenancy.TenantEntity.Status.ACTIVE
				and r.status = com.elsyah.tech.javara.core.entity.authorization.TenantRoleEntity.Status.ACTIVE
			""")
	boolean existsActiveRoleInTenant(
			@Param("resourceId") UUID resourceId, @Param("tenantId") UUID tenantId);
}
