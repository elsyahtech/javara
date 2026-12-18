package com.elsyah.tech.javara.core.entity.authorization;

import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinColumns;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Index;
import org.hibernate.annotations.CreationTimestamp;

import com.elsyah.tech.javara.core.entity.identity.UserAccountEntity;
import com.elsyah.tech.javara.core.entity.tenancy.TenantMembershipEntity;

@Entity
@Table(name = "javara_membership_role_assignments",
		indexes = @Index(name = "idx_membership_role_assignments_role", columnList = "tenant_id, role_id"))
public class MembershipRoleAssignmentEntity {

	@EmbeddedId
	private Id id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumns({
			@JoinColumn(name = "account_id", referencedColumnName = "account_id", insertable = false, updatable = false),
			@JoinColumn(name = "tenant_id", referencedColumnName = "tenant_id", insertable = false, updatable = false)
	})
	private TenantMembershipEntity membership;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumns({
			@JoinColumn(name = "tenant_id", referencedColumnName = "tenant_id", insertable = false, updatable = false),
			@JoinColumn(name = "role_id", referencedColumnName = "role_id", insertable = false, updatable = false)
	})
	private TenantRoleEntity role;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "assigned_by", nullable = false)
	private UserAccountEntity assignedBy;

	@CreationTimestamp
	@Column(name = "assigned_at", nullable = false, updatable = false)
	private Instant assignedAt;

	protected MembershipRoleAssignmentEntity() {
	}

	public MembershipRoleAssignmentEntity(TenantMembershipEntity membership, TenantRoleEntity role,
			UserAccountEntity assignedBy) {
		this.id = new Id(membership.getId().getAccountId(), membership.getId().getTenantId(), role.getRoleId());
		this.membership = membership;
		this.role = role;
		this.assignedBy = assignedBy;
	}

	public Id getId() {
		return id;
	}

	public TenantMembershipEntity getMembership() {
		return membership;
	}

	public TenantRoleEntity getRole() {
		return role;
	}

	public UserAccountEntity getAssignedBy() {
		return assignedBy;
	}

	public Instant getAssignedAt() {
		return assignedAt;
	}

	@Embeddable
	public static class Id implements Serializable {

		private static final long serialVersionUID = 1L;

		@Column(name = "account_id", nullable = false)
		private UUID accountId;

		@Column(name = "tenant_id", nullable = false)
		private UUID tenantId;

		@Column(name = "role_id", nullable = false)
		private UUID roleId;

		public Id() {
		}

		public Id(UUID accountId, UUID tenantId, UUID roleId) {
			this.accountId = accountId;
			this.tenantId = tenantId;
			this.roleId = roleId;
		}

		public UUID getAccountId() {
			return accountId;
		}

		public UUID getTenantId() {
			return tenantId;
		}

		public UUID getRoleId() {
			return roleId;
		}

		@Override
		public boolean equals(Object other) {
			if (this == other) {
				return true;
			}
			if (!(other instanceof Id that)) {
				return false;
			}
			return Objects.equals(accountId, that.accountId)
					&& Objects.equals(tenantId, that.tenantId)
					&& Objects.equals(roleId, that.roleId);
		}

		@Override
		public int hashCode() {
			return Objects.hash(accountId, tenantId, roleId);
		}
	}
}
