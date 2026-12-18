package com.elsyah.tech.javara.core.entity.tenancy;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

@Entity
@Table(name = "javara_tenants")
public class TenantEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	@Column(name = "tenant_id", nullable = false, updatable = false)
	private UUID tenantId;

	@Column(name = "tenant_key", nullable = false, unique = true, length = 64)
	private String tenantKey;

	@Column(name = "display_name", nullable = false, length = 160)
	private String displayName;

	@Enumerated(EnumType.STRING)
	@Column(name = "identity_model", nullable = false, length = 24)
	private IdentityModel identityModel = IdentityModel.GLOBAL;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 16)
	private Status status = Status.ACTIVE;

	@Column(name = "time_zone", nullable = false, length = 64)
	private String timeZone = "UTC";

	@CreationTimestamp
	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@UpdateTimestamp
	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	protected TenantEntity() {
	}

	public TenantEntity(String tenantKey, String displayName, IdentityModel identityModel) {
		this.tenantKey = tenantKey;
		this.displayName = displayName;
		this.identityModel = identityModel;
	}

	public TenantEntity(String tenantKey, String displayName, IdentityModel identityModel, String timeZone) {
		this.tenantKey = tenantKey;
		this.displayName = displayName;
		this.identityModel = identityModel;
		this.timeZone = timeZone;
	}

	public UUID getTenantId() {
		return tenantId;
	}

	public String getTenantKey() {
		return tenantKey;
	}

	public void setTenantKey(String tenantKey) {
		this.tenantKey = tenantKey;
	}

	public String getDisplayName() {
		return displayName;
	}

	public void setDisplayName(String displayName) {
		this.displayName = displayName;
	}

	public IdentityModel getIdentityModel() {
		return identityModel;
	}

	public void setIdentityModel(IdentityModel identityModel) {
		this.identityModel = identityModel;
	}

	public Status getStatus() {
		return status;
	}

	public void setStatus(Status status) {
		this.status = status;
	}

	public String getTimeZone() {
		return timeZone;
	}

	public void setTimeZone(String timeZone) {
		this.timeZone = timeZone;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(Instant createdAt) {
		this.createdAt = createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}

	public void setUpdatedAt(Instant updatedAt) {
		this.updatedAt = updatedAt;
	}

	public enum IdentityModel {
		GLOBAL,
		TENANT_LOCAL
	}

	public enum Status {
		ACTIVE,
		SUSPENDED
	}
}
