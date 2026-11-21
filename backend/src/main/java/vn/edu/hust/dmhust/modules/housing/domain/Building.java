package vn.edu.hust.dmhust.modules.housing.domain;

import java.util.Objects;
import java.util.UUID;

/**
 * A dormitory building (DEC Q-08, BQ-06, BQ-12, BQ-13, BQ-18; data-model.md §3). Its code and
 * address are trimmed; the floor count is a positive integer that never drops below the highest
 * floor a room uses. Deactivation needs every room Inactive; reactivation leaves the rooms as they
 * are; deletion is soft, final, and only for a building that never had a room.
 */
public final class Building {

  public static final int CODE_MAX = 20;
  public static final int ADDRESS_MAX = 500;

  private final UUID id;
  private String code;
  private String address;
  private int floorCount;
  private RecordStatus status;

  private Building(UUID id, String code, String address, int floorCount, RecordStatus status) {
    this.id = Objects.requireNonNull(id, "id");
    this.code = code;
    this.address = address;
    this.floorCount = floorCount;
    this.status = Objects.requireNonNull(status, "status");
  }

  /** A new ACTIVE building. */
  public static Building create(UUID id, String code, String address, Integer floorCount) {
    return new Building(
        id,
        requiredText("code", code, CODE_MAX),
        requiredText("address", address, ADDRESS_MAX),
        positive("floorCount", floorCount),
        RecordStatus.ACTIVE);
  }

  /** A stored building. */
  public static Building of(
      UUID id, String code, String address, int floorCount, RecordStatus status) {
    return new Building(id, code, address, floorCount, status);
  }

  /**
   * Applies an edit; a null argument leaves that field unchanged.
   *
   * @param highestUsedFloor the highest floor a room of this building uses, 0 when none
   * @return what changed; empty for a no-op
   * @throws HousingRuleException {@code FLOOR_COUNT_BELOW_USED_FLOOR} when the new floor count is
   *     below {@code highestUsedFloor}
   */
  public Changes edit(
      String newCode, String newAddress, Integer newFloorCount, long highestUsedFloor) {
    String nextCode = newCode == null ? code : requiredText("code", newCode, CODE_MAX);
    String nextAddress =
        newAddress == null ? address : requiredText("address", newAddress, ADDRESS_MAX);
    int nextFloorCount = newFloorCount == null ? floorCount : positive("floorCount", newFloorCount);
    Changes changes = new Changes();
    changes.put("code", code, nextCode);
    changes.put("address", address, nextAddress);
    if (changes.put("floorCount", floorCount, nextFloorCount)
        && nextFloorCount < highestUsedFloor) {
      throw new HousingRuleException(HousingError.FLOOR_COUNT_BELOW_USED_FLOOR);
    }
    code = nextCode;
    address = nextAddress;
    floorCount = nextFloorCount;
    return changes;
  }

  /**
   * @param hasNonInactiveRoom whether any room of this building is not INACTIVE
   * @return false for a no-op (already INACTIVE)
   */
  public boolean deactivate(boolean hasNonInactiveRoom) {
    if (status == RecordStatus.INACTIVE) {
      return false;
    }
    if (hasNonInactiveRoom) {
      throw new HousingRuleException(HousingError.BUILDING_HAS_ACTIVE_ROOMS);
    }
    status = RecordStatus.INACTIVE;
    return true;
  }

  /** Reactivation never touches the rooms (BQ-06c). Returns false for a no-op. */
  public boolean reactivate() {
    if (status == RecordStatus.ACTIVE) {
      return false;
    }
    status = RecordStatus.ACTIVE;
    return true;
  }

  /** A building that has, or had, a room cannot be deleted (BQ-12). */
  public void requireDeletable(boolean hasAnyRoom) {
    if (hasAnyRoom) {
      throw new HousingRuleException(HousingError.BUILDING_HAS_ROOMS);
    }
  }

  /** Room creation and leaving Inactive need an ACTIVE building (BQ-18). */
  public void requireActive() {
    if (status != RecordStatus.ACTIVE) {
      throw new HousingRuleException(HousingError.BUILDING_INACTIVE);
    }
  }

  public UUID id() {
    return id;
  }

  public String code() {
    return code;
  }

  public String address() {
    return address;
  }

  public int floorCount() {
    return floorCount;
  }

  public RecordStatus status() {
    return status;
  }

  static String requiredText(String field, String value, int max) {
    String trimmed = value == null ? "" : value.strip();
    if (trimmed.isEmpty()) {
      throw HousingRuleException.invalid(field, "Is required.");
    }
    if (trimmed.length() > max) {
      throw HousingRuleException.invalid(field, "Must have at most " + max + " characters.");
    }
    return trimmed;
  }

  static int positive(String field, Integer value) {
    if (value == null || value <= 0) {
      throw HousingRuleException.invalid(field, "Must be a positive whole number.");
    }
    return value;
  }
}
