package vn.edu.hust.dmhust.modules.housing.domain;

import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * A room type (Room v0.4 §2; BR-RT-*). Its identity, name and description are editable; its
 * capacity lives in immutable versions and its rent in effective-dated rows, so neither is ever
 * edited in place (BR-RT-09, BR-RT-11, BR-RT-18, BR-RT-28). Names are trimmed and unique ignoring
 * case over every type, Active or Inactive (BR-RT-25).
 */
public final class RoomType {

  public static final int NAME_MAX = 200;

  /** A new type with its first capacity version and initial rent, as separate records. */
  public record Created(RoomType type, CapacityVersion capacity, RentPrice rent) {}

  private final UUID id;
  private String name;
  private String description;
  private RecordStatus status;

  private RoomType(UUID id, String name, String description, RecordStatus status) {
    this.id = Objects.requireNonNull(id, "id");
    this.name = name;
    this.description = description;
    this.status = Objects.requireNonNull(status, "status");
  }

  /**
   * A new ACTIVE type, capacity version 1 and an initial rent effective on {@code today} (BR-RT-05,
   * BR-RT-07, BR-RT-19, BR-RT-21).
   */
  public static Created create(
      UUID id,
      String name,
      String description,
      Integer bedCapacity,
      Long monthlyRent,
      UUID capacityVersionId,
      UUID rentId,
      LocalDate today) {
    RoomType type =
        new RoomType(
            id,
            Building.requiredText("name", name, NAME_MAX),
            normalized(description),
            RecordStatus.ACTIVE);
    CapacityVersion capacity =
        new CapacityVersion(
            capacityVersionId, id, 1, Building.positive("bedCapacity", bedCapacity));
    if (monthlyRent == null || monthlyRent <= 0) {
      throw HousingRuleException.invalid("monthlyRent", "Must be a positive whole number of VND.");
    }
    RentPrice rent = new RentPrice(rentId, id, monthlyRent, Objects.requireNonNull(today));
    return new Created(type, capacity, rent);
  }

  public static RoomType of(UUID id, String name, String description, RecordStatus status) {
    return new RoomType(id, name, description, status);
  }

  /**
   * Edits the name and description only (BR-RT-28). A null name leaves it unchanged; {@code
   * descriptionGiven} with a null description clears it.
   */
  public Changes edit(String newName, boolean descriptionGiven, String newDescription) {
    String nextName = newName == null ? name : Building.requiredText("name", newName, NAME_MAX);
    String nextDescription = descriptionGiven ? normalized(newDescription) : description;
    Changes changes = new Changes();
    changes.put("name", name, nextName);
    changes.put("description", description, nextDescription);
    name = nextName;
    description = nextDescription;
    return changes;
  }

  /**
   * The next capacity version, or empty when the capacity is unchanged (a no-op).
   *
   * @param referenced whether a room's current association, or any pending one, uses this type
   * @throws HousingRuleException {@code ROOM_TYPE_IN_USE} when {@code referenced}
   */
  public Optional<CapacityVersion> reviseCapacity(
      CapacityVersion latest, Integer bedCapacity, boolean referenced, UUID newVersionId) {
    int capacity = Building.positive("bedCapacity", bedCapacity);
    if (capacity == latest.bedCapacity()) {
      return Optional.empty();
    }
    if (referenced) {
      throw new HousingRuleException(HousingError.ROOM_TYPE_IN_USE);
    }
    return Optional.of(new CapacityVersion(newVersionId, id, latest.versionNumber() + 1, capacity));
  }

  /**
   * Deactivation keeps every existing association and room as they are (BR-RT-22).
   *
   * @param pendingIncoming whether a future association targets this type
   * @return false for a no-op (already INACTIVE)
   * @throws HousingRuleException {@code ROOM_TYPE_HAS_PENDING_REASSIGNMENT} (BR-RT-23)
   */
  public boolean deactivate(boolean pendingIncoming) {
    if (status == RecordStatus.INACTIVE) {
      return false;
    }
    if (pendingIncoming) {
      throw new HousingRuleException(HousingError.ROOM_TYPE_HAS_PENDING_REASSIGNMENT);
    }
    status = RecordStatus.INACTIVE;
    return true;
  }

  /** Returns false for a no-op (already ACTIVE). */
  public boolean reactivate() {
    if (status == RecordStatus.ACTIVE) {
      return false;
    }
    status = RecordStatus.ACTIVE;
    return true;
  }

  /** New rooms need an ACTIVE type (BR-RT-34). */
  public void requireActive() {
    if (status != RecordStatus.ACTIVE) {
      throw new HousingRuleException(HousingError.ROOM_TYPE_INACTIVE);
    }
  }

  public UUID id() {
    return id;
  }

  public String name() {
    return name;
  }

  public String description() {
    return description;
  }

  public RecordStatus status() {
    return status;
  }

  private static String normalized(String description) {
    if (description == null) {
      return null;
    }
    String trimmed = description.strip();
    return trimmed.isEmpty() ? null : trimmed;
  }
}
