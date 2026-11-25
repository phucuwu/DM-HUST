package vn.edu.hust.dmhust.modules.housing.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.hibernate.annotations.Immutable;
import vn.edu.hust.dmhust.modules.housing.domain.TypeAssociation;

/**
 * An immutable row of {@code room_type_association}: from {@code effectiveFrom}, the room has this
 * type and capacity version (ERD v1 §8). Sprint 1 writes only the initial row, dated on the room's
 * creation date.
 */
@Entity
@Immutable
@Table(name = "room_type_association")
public class TypeAssociationEntity {

  @Id private UUID id;

  @Column(name = "room_id", nullable = false, updatable = false)
  private UUID roomId;

  @Column(name = "room_type_id", nullable = false, updatable = false)
  private UUID roomTypeId;

  @Column(name = "capacity_version_id", nullable = false, updatable = false)
  private UUID capacityVersionId;

  @Column(name = "effective_from", nullable = false, updatable = false)
  private LocalDate effectiveFrom;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "created_by", updatable = false)
  private UUID createdBy;

  protected TypeAssociationEntity() {}

  public TypeAssociationEntity(TypeAssociation association, UUID actor, Instant now) {
    this(
        association.id(),
        association.roomId(),
        association.roomTypeId(),
        association.capacityVersionId(),
        association.effectiveFrom(),
        actor,
        now);
  }

  public TypeAssociationEntity(
      UUID id,
      UUID roomId,
      UUID roomTypeId,
      UUID capacityVersionId,
      LocalDate effectiveFrom,
      UUID actor,
      Instant now) {
    this.id = id;
    this.roomId = roomId;
    this.roomTypeId = roomTypeId;
    this.capacityVersionId = capacityVersionId;
    this.effectiveFrom = effectiveFrom;
    this.createdAt = now;
    this.createdBy = actor;
  }

  public UUID getId() {
    return id;
  }
}
