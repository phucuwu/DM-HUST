package vn.edu.hust.dmhust.modules.housing.domain;

import java.util.List;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ValidationError;

/**
 * Every answer the housing module gives besides success (contracts/housing-api.md §Error codes).
 * Messages never reveal another record's data (Constitution VI): they name what the caller sent,
 * never an existing row.
 */
public enum HousingError {
  NOT_FOUND(Kind.NOT_FOUND, "The requested resource was not found."),

  BUILDING_CODE_TAKEN(Kind.CONFLICT, "Another building already uses this code."),
  FLOOR_COUNT_BELOW_USED_FLOOR(
      Kind.CONFLICT, "A room of this building is on a floor above the requested floor count."),
  BUILDING_HAS_ACTIVE_ROOMS(
      Kind.CONFLICT, "Every room of the building must be Inactive before it is deactivated."),
  BUILDING_HAS_ROOMS(Kind.CONFLICT, "A building that has rooms cannot be deleted."),
  BUILDING_INACTIVE(Kind.CONFLICT, "The building is Inactive."),
  ROOM_TYPE_NAME_TAKEN(Kind.CONFLICT, "Another room type already uses this name."),
  ROOM_TYPE_IN_USE(
      Kind.CONFLICT,
      "The capacity of a room type cannot be revised while a room uses it or will use it."),
  ROOM_TYPE_HAS_PENDING_REASSIGNMENT(
      Kind.CONFLICT, "A pending reassignment targets this room type, so it cannot be deactivated."),
  ROOM_TYPE_INACTIVE(Kind.CONFLICT, "The room type is Inactive."),
  ROOM_NUMBER_TAKEN(Kind.CONFLICT, "The building already has a room with this number."),
  ROOM_HAS_RESERVATIONS(
      Kind.CONFLICT, "The room has a current or future reservation, so it cannot be Inactive."),
  MAINTENANCE_COMPLETION_REQUIRED(
      Kind.CONFLICT,
      "A room becomes Available only by completing maintenance, which is not available yet."),
  GENERATED_OBLIGATIONS_EXIST(
      Kind.CONFLICT,
      "Payment obligations already generated for an affected billing month must be preserved."),
  RENT_CHANGE_PENDING(
      Kind.CONFLICT,
      "The room type already has a scheduled rent change; it cannot be edited, replaced or"
          + " cancelled."),
  ROOM_TYPE_CHANGE_PENDING(
      Kind.CONFLICT,
      "The room already has a scheduled room-type change; it cannot be edited, replaced or"
          + " cancelled."),
  ROOM_CAPACITY_EXCEEDED(
      Kind.CONFLICT, "The reservations of the room need more beds than the new room type has."),
  EFFECTIVE_DATE_CHANGED(
      Kind.CONFLICT, "The change can no longer take effect on this date; review the new date."),
  VERSION_CONFLICT(Kind.CONFLICT, "The record changed; reload it and try again."),
  NOT_ACCOMMODATION_STAFF(Kind.CONFLICT, "The account does not hold the Accommodation Staff role."),

  FIELD_NOT_EDITABLE(Kind.DETAIL, "Cannot be set through this operation."),
  FLOOR_OUT_OF_RANGE(Kind.DETAIL, "Is above the building's floor count."),
  REFERENCE_NOT_FOUND(Kind.DETAIL, "Refers to a record that does not exist."),
  BILLED_MONTH(Kind.DETAIL, "Has payment obligations that must be preserved."),
  INVALID(Kind.DETAIL, "Is invalid.");

  /** How the error is answered: 404, 409 with this code, or 400 with this code as a detail. */
  public enum Kind {
    NOT_FOUND,
    CONFLICT,
    DETAIL
  }

  private final Kind kind;
  private final String message;

  HousingError(Kind kind, String message) {
    this.kind = kind;
    this.message = message;
  }

  public Kind kind() {
    return kind;
  }

  public String message() {
    return message;
  }

  public DomainException exception() {
    return switch (kind) {
      case NOT_FOUND -> DomainException.notFound("NOT_FOUND", message);
      case CONFLICT -> DomainException.conflict(name(), message);
      case DETAIL -> throw new IllegalArgumentException("DETAIL error requires a field: " + name());
    };
  }

  public DomainException exception(String field, String detailMessage) {
    if (kind != Kind.DETAIL) {
      return exception();
    }
    return DomainException.validation(List.of(new ValidationError(field, name(), detailMessage)));
  }

  public static DomainException invalid(String field, String detailMessage) {
    return INVALID.exception(field, detailMessage);
  }
}
