package com.elsyah.tech.javara.repository.core.authorization;

import org.springframework.data.jpa.repository.JpaRepository;

import com.elsyah.tech.javara.entity.core.authorization.MembershipRoleAssignmentEntity;

public interface MembershipRoleAssignmentRepository
		extends JpaRepository<MembershipRoleAssignmentEntity, MembershipRoleAssignmentEntity.Id> {
}
