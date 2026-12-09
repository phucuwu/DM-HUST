package vn.edu.hust.dmhust.platform.audit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * One {@code audit_event} row. Append only: there is no setter, and Hibernate never issues an
 * UPDATE for it ({@link Immutable}).
 */
// TRACE: US-S1-F01-005 AC-S1-F01-005-01 AC-S1-F01-005-02 AC-S1-F01-005-03
@Entity
@Immutable
@Table(name = "audit_event")
public class AuditEventEntity {

  @Id private UUID id;

  @Column(name = "occurred_at", nullable = false)
  private Instant occurredAt;

  @Enumerated(EnumType.STRING)
  @Column(name = "actor_type", nullable = false, length = 20)
  private ActorType actorType;

  @Column(name = "actor_account_id")
  private UUID actorAccountId;

  @Column(name = "event_type", nullable = false, length = 100)
  private String eventType;

  @Column(name = "target_type", nullable = false, length = 50)
  private String targetType;

  @Column(name = "target_id", nullable = false, length = 100)
  private String targetId;

  @Enumerated(EnumType.STRING)
  @Column(name = "outcome", nullable = false, length = 20)
  private AuditOutcome outcome;

  @Column(name = "reason", columnDefinition = "text")
  private String reason;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "old_values", columnDefinition = "jsonb")
  private Map<String, Object> oldValues;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "new_values", columnDefinition = "jsonb")
  private Map<String, Object> newValues;

  @Column(name = "domain", length = 20)
  private String domain;

  @Column(name = "actor_role", length = 40)
  private String actorRole;

  @Column(name = "effective_at")
  private Instant effectiveAt;

  @Column(name = "corrects_event_id")
  private UUID correctsEventId;

  protected AuditEventEntity() {}

  private AuditEventEntity(
      UUID id, Instant occurredAt, AuditEntry entry, AuditOutcome outcome, String reason) {
    this.id = id;
    this.occurredAt = occurredAt;
    this.actorType = entry.actorType();
    this.actorAccountId = entry.actorAccountId();
    this.eventType = entry.eventType();
    this.targetType = entry.targetType();
    this.targetId = entry.targetId();
    this.outcome = outcome;
    this.reason = reason;
    this.oldValues = entry.oldValues();
    this.newValues = entry.newValues();
    this.domain = entry.context().domain();
    this.actorRole = entry.context().actorRole();
    this.effectiveAt = entry.context().effectiveAt();
    this.correctsEventId = entry.context().correctsEventId();
  }

  // TRACE: US-S1-F01-005 AC-S1-F01-005-01
  static AuditEventEntity success(UUID id, Instant occurredAt, AuditEntry entry) {
    return new AuditEventEntity(id, occurredAt, entry, AuditOutcome.SUCCESS, entry.reason());
  }

  // TRACE: US-S1-F01-005 AC-S1-F01-005-02
  /** A REJECTED row always carries its reason. */
  static AuditEventEntity rejected(UUID id, Instant occurredAt, AuditEntry entry, String reason) {
    if (reason == null || reason.isBlank()) {
      throw new IllegalArgumentException("A REJECTED audit row needs a reason");
    }
    return new AuditEventEntity(id, occurredAt, entry, AuditOutcome.REJECTED, reason);
  }

  public UUID getId() {
    return id;
  }

  public Instant getOccurredAt() {
    return occurredAt;
  }

  public ActorType getActorType() {
    return actorType;
  }

  public UUID getActorAccountId() {
    return actorAccountId;
  }

  public String getEventType() {
    return eventType;
  }

  public String getTargetType() {
    return targetType;
  }

  public String getTargetId() {
    return targetId;
  }

  public AuditOutcome getOutcome() {
    return outcome;
  }

  public String getReason() {
    return reason;
  }

  public Map<String, Object> getOldValues() {
    return oldValues;
  }

  public Map<String, Object> getNewValues() {
    return newValues;
  }

  public String getDomain() {
    return domain;
  }

  public String getActorRole() {
    return actorRole;
  }

  public Instant getEffectiveAt() {
    return effectiveAt;
  }

  public UUID getCorrectsEventId() {
    return correctsEventId;
  }
}
