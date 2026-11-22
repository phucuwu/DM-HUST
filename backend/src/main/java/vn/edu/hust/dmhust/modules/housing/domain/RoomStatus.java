package vn.edu.hust.dmhust.modules.housing.domain;

import java.util.function.BooleanSupplier;

/**
 * The status of a room and its Sprint 1 transition table (Room v0.4 §1.3; data-model.md §3). Status
 * is operational only: a full room stays AVAILABLE (BR-RM-01, BR-RM-40).
 */
public enum RoomStatus {
  AVAILABLE,
  UNDER_MAINTENANCE,
  INACTIVE;

  /** Whether a request changes the status. */
  public enum Transition {
    NO_OP,
    CHANGE
  }

  /**
   * Checks the move from this status to {@code target}.
   *
   * @param buildingActive whether the room's building is ACTIVE
   * @param blockingReservation asked only for a move to INACTIVE: whether a current or future
   *     reservation exists (research R5)
   * @throws HousingRuleException {@code BUILDING_INACTIVE}, {@code MAINTENANCE_COMPLETION_REQUIRED}
   *     or {@code ROOM_HAS_RESERVATIONS}
   */
  public Transition moveTo(
      RoomStatus target, boolean buildingActive, BooleanSupplier blockingReservation) {
    if (target == this) {
      return Transition.NO_OP;
    }
    if (this == INACTIVE && !buildingActive) {
      // BQ-18: no room leaves Inactive while its building is Inactive.
      throw new HousingRuleException(HousingError.BUILDING_INACTIVE);
    }
    if (target == AVAILABLE) {
      // TODO(maintenance): BR-RM-50/51, AR-2. Available follows completed maintenance (Sprint 2).
      throw new HousingRuleException(HousingError.MAINTENANCE_COMPLETION_REQUIRED);
    }
    if (target == INACTIVE && blockingReservation.getAsBoolean()) {
      throw new HousingRuleException(HousingError.ROOM_HAS_RESERVATIONS);
    }
    return Transition.CHANGE;
  }
}
