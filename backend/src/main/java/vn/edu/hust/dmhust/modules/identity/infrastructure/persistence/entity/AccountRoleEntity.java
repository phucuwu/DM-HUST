package vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.identity.domain.AccountRole;
import vn.edu.hust.dmhust.modules.identity.domain.Classification;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;

/**
 * A role held by an account ({@code account_role}). The classification column must match both the
 * account and the role; the database refuses a mismatch through composite foreign keys.
 */
// TRACE: US-S1-F02-006 AC-S1-F02-006-01 AC-S1-F02-006-02
@Entity
@Table(name = "account_role")
@IdClass(AccountRoleId.class)
public class AccountRoleEntity {

  @Id
  @Column(name = "account_id")
  private UUID accountId;

  @Id
  @Enumerated(EnumType.STRING)
  @Column(name = "role_code", length = 20)
  private RoleCode roleCode;

  @Enumerated(EnumType.STRING)
  @Column(name = "classification", nullable = false, length = 20)
  private Classification classification;

  @Column(name = "assigned_at", nullable = false)
  private Instant assignedAt;

  @Column(name = "assigned_by")
  private UUID assignedBy;

  // TRACE: US-S1-F02-006 AC-S1-F02-006-01 AC-S1-F02-006-02
  // TRACE: US-S1-F02-006 AC-S1-F02-006-02
  protected AccountRoleEntity() {}

  public AccountRoleEntity(UUID accountId, RoleCode roleCode, Instant assignedAt, UUID assignedBy) {
    this.accountId = accountId;
    this.roleCode = roleCode;
    this.classification = roleCode.classification();
    this.assignedAt = assignedAt;
    this.assignedBy = assignedBy;
  }

  public UUID getAccountId() {
    return accountId;
  }

  public RoleCode getRoleCode() {
    return roleCode;
  }

  public Classification getClassification() {
    return classification;
  }

  public Instant getAssignedAt() {
    return assignedAt;
  }

  public UUID getAssignedBy() {
    return assignedBy;
  }

  public AccountRole toDomain() {
    return new AccountRole(accountId, roleCode, classification, assignedAt, assignedBy);
  }

  public static AccountRoleEntity fromDomain(AccountRole role) {
    AccountRoleEntity entity = new AccountRoleEntity();
    entity.accountId = role.accountId();
    entity.roleCode = role.roleCode();
    entity.classification = role.classification();
    entity.assignedAt = role.assignedAt();
    entity.assignedBy = role.assignedBy();
    return entity;
  }
}
