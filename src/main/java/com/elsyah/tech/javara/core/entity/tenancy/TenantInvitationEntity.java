package com.elsyah.tech.javara.core.entity.tenancy;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinColumns;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.type.SqlTypes;

import com.elsyah.tech.javara.core.entity.authorization.TenantRoleEntity;
import com.elsyah.tech.javara.core.entity.identity.UserAccountEntity;

@Entity
@Table(name = "javara_tenant_invitations")
public class TenantInvitationEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	@Column(name = "invitation_id", nullable = false, updatable = false)
	private UUID invitationId;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "tenant_id", nullable = false)
	private TenantEntity tenant;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumns({
			@JoinColumn(name = "tenant_id", referencedColumnName = "tenant_id", insertable = false, updatable = false),
			@JoinColumn(name = "role_id", referencedColumnName = "role_id", insertable = false, updatable = false)
	})
	private TenantRoleEntity role;

	@Column(name = "role_id", nullable = false)
	private UUID roleId;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "invited_by", nullable = false)
	private UserAccountEntity invitedBy;

	@Column(name = "invited_email", nullable = false, length = 320)
	private String invitedEmail;

	@Column(name = "token_hash", nullable = false, unique = true, length = 64, columnDefinition = "char(64)")
	@JdbcTypeCode(SqlTypes.CHAR)
	private String tokenHash;

	@Column(name = "expires_at", nullable = false)
	private Instant expiresAt;

	@Column(name = "accepted_at")
	private Instant acceptedAt;

	@Column(name = "revoked_at")
	private Instant revokedAt;

	protected TenantInvitationEntity() {
	}

	public TenantInvitationEntity(TenantEntity tenant, TenantRoleEntity role, UserAccountEntity invitedBy,
			String invitedEmail, String tokenHash, Instant expiresAt) {
		this.tenant = tenant;
		this.role = role;
		this.roleId = role.getRoleId();
		this.invitedBy = invitedBy;
		this.invitedEmail = invitedEmail;
		this.tokenHash = tokenHash;
		this.expiresAt = expiresAt;
	}

	public UUID getInvitationId() {
		return invitationId;
	}

	public TenantEntity getTenant() {
		return tenant;
	}

	public TenantRoleEntity getRole() {
		return role;
	}

	public UserAccountEntity getInvitedBy() {
		return invitedBy;
	}

	public String getInvitedEmail() {
		return invitedEmail;
	}

	public void setInvitedEmail(String invitedEmail) {
		this.invitedEmail = invitedEmail;
	}

	public String getTokenHash() {
		return tokenHash;
	}

	public void setTokenHash(String tokenHash) {
		this.tokenHash = tokenHash;
	}

	public Instant getExpiresAt() {
		return expiresAt;
	}

	public void setExpiresAt(Instant expiresAt) {
		this.expiresAt = expiresAt;
	}

	public Instant getAcceptedAt() {
		return acceptedAt;
	}

	public void setAcceptedAt(Instant acceptedAt) {
		this.acceptedAt = acceptedAt;
	}

	public Instant getRevokedAt() {
		return revokedAt;
	}

	public void setRevokedAt(Instant revokedAt) {
		this.revokedAt = revokedAt;
	}
}
