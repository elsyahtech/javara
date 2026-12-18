package com.elsyah.tech.javara.core.entity.identity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;

import com.elsyah.tech.javara.core.entity.tenancy.TenantEntity;

@Entity
@Table(name = "javara_external_identities",
		indexes = @Index(name = "idx_external_identities_account_scope", columnList = "account_id, tenant_id"))
public class ExternalIdentityEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	@Column(name = "external_identity_id", nullable = false, updatable = false)
	private UUID externalIdentityId;

	@Column(name = "issuer", nullable = false, length = 1024)
	private String issuer;

	@Column(name = "subject", nullable = false, length = 512)
	private String subject;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "account_id", nullable = false)
	private UserAccountEntity account;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "tenant_id")
	private TenantEntity tenant;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "linked_by", nullable = false)
	private UserAccountEntity linkedBy;

	@CreationTimestamp
	@Column(name = "linked_at", nullable = false, updatable = false)
	private Instant linkedAt;

	@Column(name = "revoked_at")
	private Instant revokedAt;

	protected ExternalIdentityEntity() {
	}

	public ExternalIdentityEntity(String issuer, String subject, UserAccountEntity account, TenantEntity tenant,
			UserAccountEntity linkedBy) {
		this.issuer = issuer;
		this.subject = subject;
		this.account = account;
		this.tenant = tenant;
		this.linkedBy = linkedBy;
	}

	public UUID getExternalIdentityId() {
		return externalIdentityId;
	}

	public String getIssuer() {
		return issuer;
	}

	public void setIssuer(String issuer) {
		this.issuer = issuer;
	}

	public String getSubject() {
		return subject;
	}

	public void setSubject(String subject) {
		this.subject = subject;
	}

	public UserAccountEntity getAccount() {
		return account;
	}

	public TenantEntity getTenant() {
		return tenant;
	}

	public UserAccountEntity getLinkedBy() {
		return linkedBy;
	}

	public Instant getLinkedAt() {
		return linkedAt;
	}

	public Instant getRevokedAt() {
		return revokedAt;
	}

	public void setRevokedAt(Instant revokedAt) {
		this.revokedAt = revokedAt;
	}
}
