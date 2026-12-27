package vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.accommodation.domain.Clearance;

/**
 * A row of {@code clearance} (changeset accommodation-016-clearance). The Finance reference and the
 * finalization are mapped with S5, which writes them.
 */
@Entity
@Table(name = "clearance")
public class ClearanceEntity {

  @Id private UUID id;

  @Column(name = "stay_id", nullable = false, updatable = false)
  private UUID stayId;

  @Column(name = "departure_event_id", nullable = false, updatable = false)
  private UUID departureEventId;

  @Enumerated(EnumType.STRING)
  @Column(name = "status", nullable = false, length = 10)
  private Clearance.Status status;

  @Column(name = "opened_at", nullable = false, updatable = false)
  private Instant openedAt;

  @Column(name = "voided_at")
  private Instant voidedAt;

  @Column(name = "void_reason", length = 1000)
  private String voidReason;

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

  protected ClearanceEntity() {}

  public static ClearanceEntity created(Clearance clearance, UUID actor, Instant now) {
    ClearanceEntity entity = new ClearanceEntity();
    entity.id = clearance.id();
    entity.stayId = clearance.stayId();
    entity.departureEventId = clearance.departureEventId();
    entity.openedAt = clearance.openedAt();
    entity.createdAt = now;
    entity.createdBy = actor;
    entity.apply(clearance, actor, now);
    return entity;
  }

  /** Copies the mutable state of {@code clearance}, whose identity must match this row. */
  public void apply(Clearance clearance, UUID actor, Instant now) {
    if (!id.equals(clearance.id())) {
      throw new IllegalArgumentException("clearance id does not match the row");
    }
    status = clearance.status();
    voidedAt = clearance.voidedAt();
    voidReason = clearance.voidReason();
    updatedAt = now;
    updatedBy = actor;
  }

  public Clearance toDomain() {
    return new Clearance(id, stayId, departureEventId, status, openedAt, voidedAt, voidReason);
  }

  public UUID getId() {
    return id;
  }
}
