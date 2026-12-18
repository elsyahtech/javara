package com.elsyah.tech.javara.core.repository.authorization;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.elsyah.tech.javara.core.entity.authorization.MembershipRoleAssignmentEntity;

public interface MembershipRoleAssignmentRepository
		extends JpaRepository<MembershipRoleAssignmentEntity, MembershipRoleAssignmentEntity.Id> {

	@Query("""
			select case when count(a) > 0 then true else false end
			from MembershipRoleAssignmentEntity a
			join a.membership m
			join a.role r
			join TenantRolePermissionEntity rp on rp.role = r
			join rp.permission p
			join r.tenant t
			where a.id.accountId = :accountId
				and a.id.tenantId = :tenantId
				and p.permissionKey = :permissionKey
				and m.status = com.elsyah.tech.javara.core.entity.tenancy.TenantMembershipEntity.Status.ACTIVE
				and m.account.status = com.elsyah.tech.javara.core.entity.identity.UserAccountEntity.Status.ACTIVE
				and m.account.deletedAt is null
				and r.status = com.elsyah.tech.javara.core.entity.authorization.TenantRoleEntity.Status.ACTIVE
				and t.status = com.elsyah.tech.javara.core.entity.tenancy.TenantEntity.Status.ACTIVE
				and p.status = com.elsyah.tech.javara.core.entity.authorization.PermissionEntity.Status.ACTIVE
			""")
	boolean existsActivePermission(
			@Param("accountId") UUID accountId,
			@Param("tenantId") UUID tenantId,
			@Param("permissionKey") String permissionKey);
}
