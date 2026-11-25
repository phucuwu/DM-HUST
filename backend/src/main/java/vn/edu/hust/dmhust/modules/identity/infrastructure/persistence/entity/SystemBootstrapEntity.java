package vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * The single {@code INITIAL_ADMIN} row ({@code system_bootstrap}). Its primary key serialises
 * concurrent bootstrap attempts; its existence means bootstrap is complete (BR-AUTH-85, 86).
 */
// TRACE: US-S1-F02-001 AC-S1-F02-001-05
@Entity
@Immutable
@Table(name = "system_bootstrap")
public class SystemBootstrapEntity {

  public static final String INITIAL_ADMIN = "INITIAL_ADMIN";

  @Id
  @Column(name = "bootstrap_key", length = 20)
  private String bootstrapKey;

  @Column(name = "account_id", nullable = false)
  private UUID accountId;

  @Column(name = "completed_at", nullable = false)
  private Instant completedAt;

  // TRACE: US-S1-F02-001 AC-S1-F02-001-05
  protected SystemBootstrapEntity() {}

  public SystemBootstrapEntity(UUID accountId, Instant completedAt) {
    this.bootstrapKey = INITIAL_ADMIN;
    this.accountId = accountId;
    this.completedAt = completedAt;
  }

  public String getBootstrapKey() {
    return bootstrapKey;
  }

  public UUID getAccountId() {
    return accountId;
  }

  public Instant getCompletedAt() {
    return completedAt;
  }
}
