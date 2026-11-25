package vn.edu.hust.dmhust.modules.housing.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Filter;
import vn.edu.hust.dmhust.modules.housing.domain.Building;
import vn.edu.hust.dmhust.modules.housing.domain.RecordStatus;
import vn.edu.hust.dmhust.platform.persistence.softdelete.SoftDeletableEntity;

/**
 * A row of {@code building} (changeset housing-001-building), the one soft-deletable table. The
 * platform filter hides deleted rows from every query, including locked loads (research R4).
 */
@Entity
@Table(name = "building")
@Filter(name = SoftDeletableEntity.FILTER)
public class BuildingEntity extends SoftDeletableEntity {

  @Id private UUID id;

  @Column(name = "code", nullable = false, length = 20)
  private String code;

  @Column(name = "address", nullable = false, length = 500)
  private String address;

  @Column(name = "floor_count", nullable = false)
  private int floorCount;

  @Enumerated(EnumType.STRING)
  @Column(name = "status", nullable = false, length = 10)
  private RecordStatus status;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "created_by", updatable = false)
  private UUID createdBy;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  @Column(name = "updated_by")
  private UUID updatedBy;

  /** Null until first persisted, so a save of a new row is an insert. */
  @Version
  @Column(name = "version", nullable = false)
  private Long version;

  protected BuildingEntity() {}

  public static BuildingEntity created(Building building, UUID actor, Instant now) {
    BuildingEntity entity = new BuildingEntity();
    entity.id = building.id();
    entity.createdAt = now;
    entity.createdBy = actor;
    entity.apply(building, actor, now);
    return entity;
  }

  public Building toDomain() {
    return Building.of(id, code, address, floorCount, status);
  }

  /** Copies the domain state and stamps the change. */
  public void apply(Building building, UUID actor, Instant now) {
    code = building.code();
    address = building.address();
    floorCount = building.floorCount();
    status = building.status();
    updatedAt = now;
    updatedBy = actor;
  }

  public void stamp(UUID actor, Instant now) {
    updatedAt = now;
    updatedBy = actor;
  }

  public UUID getId() {
    return id;
  }

  public String getCode() {
    return code;
  }

  public String getAddress() {
    return address;
  }

  public int getFloorCount() {
    return floorCount;
  }

  public RecordStatus getStatus() {
    return status;
  }

  public long getVersion() {
    return version == null ? 0 : version;
  }
}
