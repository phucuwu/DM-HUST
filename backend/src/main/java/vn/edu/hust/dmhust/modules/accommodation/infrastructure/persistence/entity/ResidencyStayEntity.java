package vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.accommodation.domain.ResidencyStay;

/** A row of {@code residency_stay} (changeset accommodation-006-residency-stay). */
@Entity
@Table(name = "residency_stay")
public class ResidencyStayEntity {

  @Id private UUID id;

  @Column(name = "student_account_id", nullable = false, updatable = false)
  private UUID studentAccountId;

  @Column(name = "status", nullable = false, length = 10)
  private String status;

  @Column(name = "revision", nullable = false)
  private long revision;

  @Column(name = "opened_at", nullable = false)
  private Instant openedAt;

  @Column(name = "closed_at")
  private Instant closedAt;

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

  protected ResidencyStayEntity() {}

  public static ResidencyStayEntity created(ResidencyStay stay, UUID actor, Instant now) {
    ResidencyStayEntity entity = new ResidencyStayEntity();
    entity.id = stay.id();
    entity.studentAccountId = stay.studentAccountId();
    entity.createdAt = now;
    entity.createdBy = actor;
    entity.apply(stay, actor, now);
    return entity;
  }

  /** Copies the mutable state of {@code stay}, whose identity must match this row. */
  public void apply(ResidencyStay stay, UUID actor, Instant now) {
    if (!id.equals(stay.id())) {
      throw new IllegalArgumentException("stay id does not match the row");
    }
    status = stay.closedAt() == null ? "OPEN" : "CLOSED";
    revision = stay.revision();
    openedAt = stay.openedAt();
    closedAt = stay.closedAt();
    updatedAt = now;
    updatedBy = actor;
  }

  public ResidencyStay toDomain() {
    return new ResidencyStay(id, studentAccountId, revision, openedAt, closedAt);
  }

  public UUID getId() {
    return id;
  }
}
