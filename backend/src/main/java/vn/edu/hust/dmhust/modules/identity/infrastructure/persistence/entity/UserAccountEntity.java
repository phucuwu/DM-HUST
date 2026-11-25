package vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.identity.domain.Classification;
import vn.edu.hust.dmhust.modules.identity.domain.UserAccount;

/**
 * A DMS account ({@code user_account}, ERD v1 §4). The lockout columns and session-related state
 * are changed only through the account/session repository contracts, never by loading and saving
 * this entity, so concurrent requests cannot overwrite each other's changes.
 */
// TRACE: US-S1-F02-006 AC-S1-F02-006-01 AC-S1-F02-006-04
@Entity
@Table(name = "user_account")
public class UserAccountEntity {

  @Id private UUID id;

  @Column(name = "login_email", nullable = false, length = 254)
  private String loginEmail;

  @Enumerated(EnumType.STRING)
  @Column(name = "classification", nullable = false, length = 20, updatable = false)
  private Classification classification;

  @Column(name = "full_name", length = 200)
  private String fullName;

  @Column(name = "password_hash", nullable = false)
  private String passwordHash;

  @Column(name = "must_change_password", nullable = false)
  private boolean mustChangePassword;

  @Column(name = "password_changed_at")
  private Instant passwordChangedAt;

  @Column(name = "failed_login_count", nullable = false, insertable = false, updatable = false)
  private int failedLoginCount;

  @Column(name = "locked_until", insertable = false, updatable = false)
  private Instant lockedUntil;

  @Column(name = "is_active", nullable = false)
  private boolean active;

  @Column(name = "deactivated_at")
  private Instant deactivatedAt;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "created_by", updatable = false)
  private UUID createdBy;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  @Column(name = "updated_by")
  private UUID updatedBy;

  @Version
  @Column(name = "version", nullable = false)
  private long version;

  // TRACE: US-S1-F02-006 AC-S1-F02-006-01 AC-S1-F02-006-04
  protected UserAccountEntity() {}

  private UserAccountEntity(
      UUID id,
      String loginEmail,
      Classification classification,
      String fullName,
      String passwordHash,
      boolean mustChangePassword,
      Instant now,
      UUID actor) {
    this.id = Objects.requireNonNull(id);
    this.loginEmail = Objects.requireNonNull(loginEmail).strip();
    this.classification = Objects.requireNonNull(classification);
    this.fullName = fullName;
    this.passwordHash = Objects.requireNonNull(passwordHash);
    this.mustChangePassword = mustChangePassword;
    this.passwordChangedAt = now;
    this.active = true;
    this.createdAt = now;
    this.createdBy = actor;
    this.updatedAt = now;
    this.updatedBy = actor;
  }

  /** A self-registered student (BQ-26): no full name on the account, password not temporary. */
  public static UserAccountEntity newStudent(
      UUID id, String email, String passwordHash, Instant now) {
    return new UserAccountEntity(
        id, email, Classification.STUDENT, null, passwordHash, false, now, null);
  }

  /** A staff account; {@code temporaryPassword} forces a change at first sign-in. */
  public static UserAccountEntity newStaff(
      UUID id,
      String email,
      String fullName,
      String passwordHash,
      boolean temporaryPassword,
      Instant now,
      UUID createdBy) {
    return new UserAccountEntity(
        id,
        email,
        Classification.STAFF,
        Objects.requireNonNull(fullName),
        passwordHash,
        temporaryPassword,
        now,
        createdBy);
  }

  public UUID getId() {
    return id;
  }

  public String getLoginEmail() {
    return loginEmail;
  }

  public Classification getClassification() {
    return classification;
  }

  public String getFullName() {
    return fullName;
  }

  public String getPasswordHash() {
    return passwordHash;
  }

  public boolean isMustChangePassword() {
    return mustChangePassword;
  }

  public Instant getPasswordChangedAt() {
    return passwordChangedAt;
  }

  public int getFailedLoginCount() {
    return failedLoginCount;
  }

  public Instant getLockedUntil() {
    return lockedUntil;
  }

  public boolean isActive() {
    return active;
  }

  public Instant getDeactivatedAt() {
    return deactivatedAt;
  }

  public long getVersion() {
    return version;
  }

  public UserAccount toDomain() {
    return new UserAccount(
        id,
        loginEmail,
        classification,
        fullName,
        passwordHash,
        mustChangePassword,
        passwordChangedAt,
        failedLoginCount,
        lockedUntil,
        active,
        deactivatedAt,
        createdAt,
        createdBy,
        updatedAt,
        updatedBy,
        version);
  }

  public static UserAccountEntity fromDomain(UserAccount account) {
    UserAccountEntity entity = new UserAccountEntity();
    entity.id = account.id();
    entity.loginEmail = account.loginEmail();
    entity.classification = account.classification();
    entity.fullName = account.fullName();
    entity.passwordHash = account.passwordHash();
    entity.mustChangePassword = account.mustChangePassword();
    entity.passwordChangedAt = account.passwordChangedAt();
    entity.failedLoginCount = account.failedLoginCount();
    entity.lockedUntil = account.lockedUntil();
    entity.active = account.active();
    entity.deactivatedAt = account.deactivatedAt();
    entity.createdAt = account.createdAt();
    entity.createdBy = account.createdBy();
    entity.updatedAt = account.updatedAt();
    entity.updatedBy = account.updatedBy();
    entity.version = account.version();
    return entity;
  }
}
