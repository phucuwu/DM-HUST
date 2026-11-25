package vn.edu.hust.dmhust.modules.housing.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;
import vn.edu.hust.dmhust.modules.housing.domain.CapacityVersion;

/** An immutable row of {@code room_type_capacity_version} (BR-RT-11, BR-RT-19, BR-RT-30). */
@Entity
@Immutable
@Table(name = "room_type_capacity_version")
public class CapacityVersionEntity {

  @Id private UUID id;

  @Column(name = "room_type_id", nullable = false, updatable = false)
  private UUID roomTypeId;

  @Column(name = "version_number", nullable = false, updatable = false)
  private int versionNumber;

  @Column(name = "bed_capacity", nullable = false, updatable = false)
  private int bedCapacity;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "created_by", updatable = false)
  private UUID createdBy;

  protected CapacityVersionEntity() {}

  public CapacityVersionEntity(CapacityVersion version, UUID actor, Instant now) {
    this.id = version.id();
    this.roomTypeId = version.roomTypeId();
    this.versionNumber = version.versionNumber();
    this.bedCapacity = version.bedCapacity();
    this.createdAt = now;
    this.createdBy = actor;
  }

  public CapacityVersion toDomain() {
    return new CapacityVersion(id, roomTypeId, versionNumber, bedCapacity);
  }

  public UUID getId() {
    return id;
  }
}
