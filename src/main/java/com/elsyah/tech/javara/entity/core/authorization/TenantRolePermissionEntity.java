package com.elsyah.tech.javara.entity.core.authorization;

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
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;
import jakarta.persistence.Index;
import org.hibernate.annotations.CreationTimestamp;

@Entity
@Table(name = "javara_tenant_role_permissions",
		indexes = @Index(name = "idx_tenant_role_permissions_permission", columnList = "permission_key"))
public class TenantRolePermissionEntity {

	@EmbeddedId
	private Id id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@MapsId("roleId")
	@JoinColumn(name = "role_id", nullable = false)
	private TenantRoleEntity role;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@MapsId("permissionKey")
	@JoinColumn(name = "permission_key", nullable = false)
	private PermissionEntity permission;

	@CreationTimestamp
	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	protected TenantRolePermissionEntity() {
	}

	public TenantRolePermissionEntity(TenantRoleEntity role, PermissionEntity permission) {
		this.role = role;
		this.permission = permission;
		this.id = new Id(role.getRoleId(), permission.getPermissionKey());
	}

	public Id getId() {
		return id;
	}

	public TenantRoleEntity getRole() {
		return role;
	}

	public PermissionEntity getPermission() {
		return permission;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	@Embeddable
	public static class Id implements Serializable {

		private static final long serialVersionUID = 1L;

		@Column(name = "role_id", nullable = false)
		private UUID roleId;

		@Column(name = "permission_key", nullable = false, length = 160)
		private String permissionKey;

		public Id() {
		}

		public Id(UUID roleId, String permissionKey) {
			this.roleId = roleId;
			this.permissionKey = permissionKey;
		}

		public UUID getRoleId() {
			return roleId;
		}

		public String getPermissionKey() {
			return permissionKey;
		}

		@Override
		public boolean equals(Object other) {
			if (this == other) {
				return true;
			}
			if (!(other instanceof Id that)) {
				return false;
			}
			return Objects.equals(roleId, that.roleId) && Objects.equals(permissionKey, that.permissionKey);
		}

		@Override
		public int hashCode() {
			return Objects.hash(roleId, permissionKey);
		}
	}
}
