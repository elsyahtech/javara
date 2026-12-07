package com.elsyah.tech.javara.entity.user;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.SQLRestriction;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Id;
import jakarta.persistence.Version;

/**
 * UserEntity is a JPA entity that represents the "javara_users" table in the database.
 * 
 * @author Elmansyah
 * @version 1.0.0
 * @since 2026-11-18
 * @contact https://www.linkedin.com/in/elmansyah
 */
@Entity 
@Table (name = "javara_users")
@SQLRestriction("deleted_at IS NULL")
public class UserEntity {
    /* 
    * Id is a unique identifier for each user. 
    * Length is set to 36 to accommodate UUIDs. It is marked as the primary key and cannot be null.
    */
    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    /* Email is required and unique among javara_users that have not been soft-deleted. */
    @Column (name = "email", nullable = false)
    private String email;

    @Column(name = "identity_tenant_id")
    private UUID identityTenantId;

    @Column(name = "authentication_source", nullable = false)
    @Enumerated(EnumType.STRING)
    private AuthenticationSource authenticationSource = AuthenticationSource.LOCAL;

    @Column (name = "password")
    private String password;

    /* isActive indicates whether the user account is active. It defaults to true and cannot be null. */
    @Column (name = "is_active", nullable = false)
    private Boolean isActive = true;

    @Column(name = "email_verified", nullable = false)
    private boolean emailVerified = true;

    @Column(name = "password_reset_required", nullable = false)
    private boolean passwordResetRequired;

    @Column(name = "password_reset_support_required", nullable = false)
    private boolean passwordResetSupportRequired;

    @Column(name = "mfa_recovery_required", nullable = false)
    private boolean mfaRecoveryRequired;

    @Column(name = "failed_login_attempts", nullable = false)
    private int failedLoginAttempts;

    @Column(name = "login_failure_window_started_at")
    private Instant loginFailureWindowStartedAt;

    @Column(name = "failed_mfa_attempts", nullable = false)
    private int failedMfaAttempts;

    @Column(name = "mfa_failure_window_started_at")
    private Instant mfaFailureWindowStartedAt;

    @Column(name = "account_locked_until")
    private Instant accountLockedUntil;

    @Column(name = "failed_authentication_risk_until")
    private Instant failedAuthenticationRiskUntil;

    @Column(name = "last_successful_source_hash", length = 64)
    private String lastSuccessfulSourceHash;

    @ElementCollection
    @CollectionTable(
            name = "javara_user_compromised_password_hashes",
            joinColumns = @JoinColumn(name = "user_id"))
    @Column(name = "password_hash", nullable = false, length = 255)
    private List<String> compromisedPasswordHashes = new ArrayList<>();

    @Column(name = "pending_email")
    private String pendingEmail;

    /* createdAt is automatically set to the current timestamp when the user is created. It cannot be null and cannot be updated. */
    @CreationTimestamp 
    @Column (name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    /* updatedAt is automatically set to the current timestamp whenever the user entity is updated. */
    @Column (name = "updated_at")
    private Instant updatedAt;

    /* deletedAt is used to implement soft deletion. If this field is set, the user is considered deleted. */
    @Column (name = "deleted_at")
    private Instant deletedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    /* Getters and setters for the fields. These methods allow access to the private fields of the class. */
    public UUID getId(){ return id; }
    public void setId(UUID id) { this.id = id; }

    /* Getters and setters for the fields. These methods allow access to the private fields of the class. */
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public UUID getIdentityTenantId() { return identityTenantId; }
    public void setIdentityTenantId(UUID identityTenantId) {
        this.identityTenantId = identityTenantId;
    }

    public AuthenticationSource getAuthenticationSource() { return authenticationSource; }
    public void setAuthenticationSource(AuthenticationSource authenticationSource) {
        this.authenticationSource = authenticationSource;
    }

    /* Getters and setters for the fields. These methods allow access to the private fields of the class. */
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }

    /* Getters and setters for the fields. These methods allow access to the private fields of the class. */
    public Boolean getIsActive() { return isActive; }
    public void setIsActive(Boolean isActive) { this.isActive = isActive; }

    public boolean isEmailVerified() { return emailVerified; }
    public void setEmailVerified(boolean emailVerified) { this.emailVerified = emailVerified; }

    public boolean isPasswordResetRequired() { return passwordResetRequired; }
    public void setPasswordResetRequired(boolean passwordResetRequired) {
        this.passwordResetRequired = passwordResetRequired;
    }

    public boolean isPasswordResetSupportRequired() { return passwordResetSupportRequired; }
    public void setPasswordResetSupportRequired(boolean passwordResetSupportRequired) {
        this.passwordResetSupportRequired = passwordResetSupportRequired;
    }

    public boolean isMfaRecoveryRequired() { return mfaRecoveryRequired; }
    public void setMfaRecoveryRequired(boolean mfaRecoveryRequired) {
        this.mfaRecoveryRequired = mfaRecoveryRequired;
    }

    public int getFailedLoginAttempts() { return failedLoginAttempts; }
    public void setFailedLoginAttempts(int failedLoginAttempts) {
        this.failedLoginAttempts = failedLoginAttempts;
    }

    public Instant getLoginFailureWindowStartedAt() { return loginFailureWindowStartedAt; }
    public void setLoginFailureWindowStartedAt(Instant loginFailureWindowStartedAt) {
        this.loginFailureWindowStartedAt = loginFailureWindowStartedAt;
    }

    public int getFailedMfaAttempts() { return failedMfaAttempts; }
    public void setFailedMfaAttempts(int failedMfaAttempts) {
        this.failedMfaAttempts = failedMfaAttempts;
    }

    public Instant getMfaFailureWindowStartedAt() { return mfaFailureWindowStartedAt; }
    public void setMfaFailureWindowStartedAt(Instant mfaFailureWindowStartedAt) {
        this.mfaFailureWindowStartedAt = mfaFailureWindowStartedAt;
    }

    public Instant getAccountLockedUntil() { return accountLockedUntil; }
    public void setAccountLockedUntil(Instant accountLockedUntil) {
        this.accountLockedUntil = accountLockedUntil;
    }

    public Instant getFailedAuthenticationRiskUntil() {
        return failedAuthenticationRiskUntil;
    }
    public void setFailedAuthenticationRiskUntil(Instant failedAuthenticationRiskUntil) {
        this.failedAuthenticationRiskUntil = failedAuthenticationRiskUntil;
    }

    public String getLastSuccessfulSourceHash() { return lastSuccessfulSourceHash; }
    public void setLastSuccessfulSourceHash(String lastSuccessfulSourceHash) {
        this.lastSuccessfulSourceHash = lastSuccessfulSourceHash;
    }

    public List<String> getCompromisedPasswordHashes() { return compromisedPasswordHashes; }

    public String getPendingEmail() { return pendingEmail; }
    public void setPendingEmail(String pendingEmail) { this.pendingEmail = pendingEmail; }

    /* Getters and setters for the fields. These methods allow access to the private fields of the class. */
    public Instant getCreatedAt() { return createdAt; }

    /* Getters and setters for the fields. These methods allow access to the private fields of the class. */
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

    /* Getters and setters for the fields. These methods allow access to the private fields of the class. */
    public Instant getDeletedAt() { return deletedAt; }
    public void setDeletedAt(Instant deletedAt) { this.deletedAt = deletedAt; }

    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }
}
