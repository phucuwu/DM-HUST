package vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.entity;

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
import org.springframework.data.domain.Persistable;
import vn.edu.hust.dmhust.modules.accommodation.domain.ResidencyEvent;

/** An appended row of {@code residency_event} (changeset accommodation-012-residency-event). */
@Entity
@Immutable
@Table(name = "residency_event")
public class ResidencyEventEntity implements Persistable<UUID> {

  @Id private UUID id;

  @Column(name = "assignment_id", nullable = false)
  private UUID assignmentId;

  @Enumerated(EnumType.STRING)
  @Column(name = "event_type", nullable = false, length = 20)
  private ResidencyEvent.Type type;

  @Column(name = "effective_at", nullable = false)
  private Instant effectiveAt;

  @Column(name = "recorded_at", nullable = false)
  private Instant recordedAt;

  @Column(name = "actor_account_id", nullable = false)
  private UUID actorAccountId;

  @Column(name = "stay_id")
  private UUID stayId;

  @Column(name = "stay_revision")
  private Long stayRevision;

  @Column(name = "reason", length = 1000)
  private String reason;

  @Column(name = "target_event_id")
  private UUID targetEventId;

  @Column(name = "linked_event_id")
  private UUID linkedEventId;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "old_values", columnDefinition = "jsonb")
  private Map<String, String> oldValues;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "new_values", columnDefinition = "jsonb")
  private Map<String, String> newValues;

  protected ResidencyEventEntity() {}

  public ResidencyEventEntity(ResidencyEvent event) {
    id = event.id();
    assignmentId = event.assignmentId();
    type = event.type();
    effectiveAt = event.effectiveAt();
    recordedAt = event.recordedAt();
    actorAccountId = event.actorAccountId();
    stayId = event.stayId();
    stayRevision = event.stayRevision();
    reason = event.reason();
    targetEventId = event.targetEventId();
    linkedEventId = event.linkedEventId();
    oldValues = event.oldValues();
    newValues = event.newValues();
  }

  public ResidencyEvent toDomain() {
    return new ResidencyEvent(
        id,
        assignmentId,
        stayId,
        stayRevision,
        type,
        effectiveAt,
        recordedAt,
        actorAccountId,
        reason,
        targetEventId,
        linkedEventId,
        oldValues,
        newValues);
  }

  @Override
  public UUID getId() {
    return id;
  }

  /** Rows are only ever inserted, so saving one never reads or merges. */
  @Override
  public boolean isNew() {
    return true;
  }
}
