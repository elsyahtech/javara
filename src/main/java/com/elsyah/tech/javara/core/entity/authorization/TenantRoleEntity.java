package com.elsyah.tech.javara.core.entity.authorization;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import com.elsyah.tech.javara.core.entity.tenancy.TenantEntity;

@Entity
@Table(name = "javara_tenant_roles",
		uniqueConstraints = {
				@UniqueConstraint(name = "uq_tenant_roles_tenant_role_key", columnNames = { "tenant_id", "role_key" }),
				@UniqueConstraint(name = "uq_tenant_roles_tenant_role_id", columnNames = { "tenant_id", "role_id" })
		},
		indexes = @Index(name = "idx_tenant_roles_tenant_status", columnList = "tenant_id, status"))
public class TenantRoleEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	@Column(name = "role_id", nullable = false, updatable = false)
	private UUID roleId;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "tenant_id", nullable = false)
	private TenantEntity tenant;

	@Column(name = "role_key", nullable = false, length = 64)
	private String roleKey;

	@Column(name = "name", nullable = false, length = 120)
	private String name;

	@Column(name = "description", length = 500)
	private String description;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 16)
	private Status status = Status.ACTIVE;

	@CreationTimestamp
	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@UpdateTimestamp
	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	protected TenantRoleEntity() {
	}

	public TenantRoleEntity(TenantEntity tenant, String roleKey, String name, String description) {
		this.tenant = tenant;
		this.roleKey = roleKey;
		this.name = name;
		this.description = description;
	}

	public UUID getRoleId() {
		return roleId;
	}

	public TenantEntity getTenant() {
		return tenant;
	}

	public String getRoleKey() {
		return roleKey;
	}

	public void setRoleKey(String roleKey) {
		this.roleKey = roleKey;
	}

	public String getName() {
		return name;
	}

	public void setName(String name) {
		this.name = name;
	}

	public String getDescription() {
		return description;
	}

	public void setDescription(String description) {
		this.description = description;
	}

	public Status getStatus() {
		return status;
	}

	public void setStatus(Status status) {
		this.status = status;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}

	public void setUpdatedAt(Instant updatedAt) {
		this.updatedAt = updatedAt;
	}

	public enum Status {
		ACTIVE,
		DISABLED,
		DELETED
	}
}
