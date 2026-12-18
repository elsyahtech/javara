package com.elsyah.tech.javara.core.entity.installation;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

@Entity
@Table(name = "javara_installation_settings")
public class InstallationSettingEntity {

	public static final UUID SINGLETON_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");

	@Id
	@Column(name = "settings_id", nullable = false, updatable = false)
	private UUID settingsId = SINGLETON_ID;

	@Enumerated(EnumType.STRING)
	@Column(name = "tenancy_mode", nullable = false, length = 16)
	private TenancyMode tenancyMode;

	@Column(name = "default_tenant_time_zone", nullable = false, length = 64)
	private String defaultTenantTimeZone = "UTC";

	@CreationTimestamp
	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@UpdateTimestamp
	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	protected InstallationSettingEntity() {
	}

	public InstallationSettingEntity(TenancyMode tenancyMode) {
		this(tenancyMode, "UTC");
	}

	public InstallationSettingEntity(TenancyMode tenancyMode, String defaultTenantTimeZone) {
		this.tenancyMode = tenancyMode;
		this.defaultTenantTimeZone = defaultTenantTimeZone;
	}

	public UUID getSettingsId() {
		return settingsId;
	}

	public TenancyMode getTenancyMode() {
		return tenancyMode;
	}

	public void setTenancyMode(TenancyMode tenancyMode) {
		this.tenancyMode = tenancyMode;
	}

	public String getDefaultTenantTimeZone() {
		return defaultTenantTimeZone;
	}

	public void setDefaultTenantTimeZone(String defaultTenantTimeZone) {
		this.defaultTenantTimeZone = defaultTenantTimeZone;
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

	public enum TenancyMode {
		SINGLE,
		SHARED
	}
}
