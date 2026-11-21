package vn.edu.hust.dmhust.modules.housing.domain;

import java.util.Objects;
import java.util.UUID;

/**
 * A room (Room v0.4 §1). Its building and floor never change (BR-RM-35); its number is trimmed and
 * unique in the building ignoring case (BR-RM-03); it stores no capacity and no rent, which come
 * from its current room-type association (BR-RM-39).
 */
public final class Room {

  public static final int NUMBER_MAX = 20;

  private final UUID id;
  private final UUID buildingId;
  private final Floor floor;
  private String roomNumber;
  private RoomStatus status;

  private Room(UUID id, UUID buildingId, Floor floor, String roomNumber, RoomStatus status) {
    this.id = Objects.requireNonNull(id, "id");
    this.buildingId = Objects.requireNonNull(buildingId, "buildingId");
    this.floor = Objects.requireNonNull(floor, "floor");
    this.roomNumber = roomNumber;
    this.status = Objects.requireNonNull(status, "status");
  }

  /**
   * A new AVAILABLE room in {@code building}, which must be ACTIVE, on a floor within its floor
   * count, of an ACTIVE {@code type} (BR-RM-02, BR-RM-38, BR-RM-52, BR-RT-34; BQ-13, BQ-18).
   */
  public static Room create(
      UUID id, Building building, String floor, String roomNumber, RoomType type) {
    building.requireActive();
    Floor parsed = Floor.parse(floor);
    parsed.requireWithin(building.floorCount());
    String number = Building.requiredText("roomNumber", roomNumber, NUMBER_MAX);
    type.requireActive();
    return new Room(id, building.id(), parsed, number, RoomStatus.AVAILABLE);
  }

  public static Room of(
      UUID id, UUID buildingId, String floor, String roomNumber, RoomStatus status) {
    return new Room(id, buildingId, Floor.parse(floor), roomNumber, status);
  }

  /** Changes the number only; returns what changed. */
  public Changes renumber(String newNumber) {
    String next = Building.requiredText("roomNumber", newNumber, NUMBER_MAX);
    Changes changes = new Changes();
    changes.put("roomNumber", roomNumber, next);
    roomNumber = next;
    return changes;
  }

  /** Applies the transition table; see {@link RoomStatus#moveTo}. */
  public Changes changeStatus(
      RoomStatus target, boolean buildingActive, java.util.function.BooleanSupplier blocking) {
    Changes changes = new Changes();
    if (status.moveTo(target, buildingActive, blocking) == RoomStatus.Transition.CHANGE) {
      changes.put("status", status.name(), target.name());
      status = target;
    }
    return changes;
  }

  public UUID id() {
    return id;
  }

  public UUID buildingId() {
    return buildingId;
  }

  public Floor floor() {
    return floor;
  }

  public String roomNumber() {
    return roomNumber;
  }

  public RoomStatus status() {
    return status;
  }
}
