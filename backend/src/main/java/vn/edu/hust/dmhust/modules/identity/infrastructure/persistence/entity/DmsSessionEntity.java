package vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * A DMS session ({@code dms_session}). Deliberately no {@code @Version} (FND-38): rows are inserted
 * here and changed only by the conditional statements of the account/session repository contracts,
 * so a touch can never undo a revocation.
 */
// TRACE: US-S1-F02-003 AC-S1-F02-003-09
@Entity
@Table(name = "dms_session")
public class DmsSessionEntity {

  @Id private UUID id;

  @Column(name = "account_id", nullable = false, updatable = false)
  private UUID accountId;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "last_activity_at", nullable = false, updatable = false)
  private Instant lastActivityAt;

  @Column(name = "revoked_at", updatable = false)
  private Instant revokedAt;

  @Column(name = "revocation_reason", length = 20, updatable = false)
  private String revocationReason;

  // TRACE: US-S1-F02-003 AC-S1-F02-003-09
  protected DmsSessionEntity() {}

  public DmsSessionEntity(UUID id, UUID accountId, Instant now) {
    this.id = id;
    this.accountId = accountId;
    this.createdAt = now;
    this.lastActivityAt = now;
  }

  public UUID getId() {
    return id;
  }

  public UUID getAccountId() {
    return accountId;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public Instant getLastActivityAt() {
    return lastActivityAt;
  }

  public Instant getRevokedAt() {
    return revokedAt;
  }

  public String getRevocationReason() {
    return revocationReason;
  }
}
