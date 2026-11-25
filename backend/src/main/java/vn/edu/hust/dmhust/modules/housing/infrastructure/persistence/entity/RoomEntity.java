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
import vn.edu.hust.dmhust.modules.housing.domain.Room;
import vn.edu.hust.dmhust.modules.housing.domain.RoomStatus;

/**
 * A row of {@code room} (changeset housing-003-room). It holds no capacity and no rent (BR-RM-39);
 * its building and floor are never updated (BR-RM-35). Never deleted (BR-RM-13).
 */
@Entity
@Table(name = "room")
public class RoomEntity {

  @Id private UUID id;

  @Column(name = "building_id", nullable = false, updatable = false)
  private UUID buildingId;

  @Column(name = "floor", nullable = false, length = 20, updatable = false)
  private String floor;

  @Column(name = "room_number", nullable = false, length = 20)
  private String roomNumber;

  @Enumerated(EnumType.STRING)
  @Column(name = "status", nullable = false, length = 20)
  private RoomStatus status;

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
  private Long version;

  protected RoomEntity() {}

  public static RoomEntity created(Room room, UUID actor, Instant now) {
    RoomEntity entity = new RoomEntity();
    entity.id = room.id();
    entity.buildingId = room.buildingId();
    entity.floor = room.floor().text();
    entity.createdAt = now;
    entity.createdBy = actor;
    entity.apply(room, actor, now);
    return entity;
  }

  public Room toDomain() {
    return Room.of(id, buildingId, floor, roomNumber, status);
  }

  public void apply(Room room, UUID actor, Instant now) {
    roomNumber = room.roomNumber();
    status = room.status();
    updatedAt = now;
    updatedBy = actor;
  }

  public UUID getId() {
    return id;
  }

  public UUID getBuildingId() {
    return buildingId;
  }

  public String getFloor() {
    return floor;
  }

  public String getRoomNumber() {
    return roomNumber;
  }

  public RoomStatus getStatus() {
    return status;
  }

  public long getVersion() {
    return version == null ? 0 : version;
  }
}
