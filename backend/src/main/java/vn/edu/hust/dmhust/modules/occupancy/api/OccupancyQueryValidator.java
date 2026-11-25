package vn.edu.hust.dmhust.modules.occupancy.api;

import java.util.List;
import java.util.Set;
import vn.edu.hust.dmhust.platform.web.ApiError;
import vn.edu.hust.dmhust.platform.web.InvalidRequestException;

/** Validates optional query parameters at the occupancy HTTP boundary. */
final class OccupancyQueryValidator {
  private static final int MAX_BUILDING_LENGTH = 20;
  private static final Set<String> VALID_ROOM_STATUSES =
      Set.of("Available", "UnderMaintenance", "Inactive");

  private OccupancyQueryValidator() {}

  static String validateBuilding(String building) {
    if (building == null) {
      return null;
    }
    if (building.isBlank()) {
      throw new InvalidRequestException(
          List.of(new ApiError.FieldError("building", "NOT_BLANK", "Must not be blank.")));
    }
    if (building.length() > MAX_BUILDING_LENGTH) {
      throw new InvalidRequestException(
          List.of(
              new ApiError.FieldError(
                  "building", "SIZE", "Must be at most " + MAX_BUILDING_LENGTH + " characters.")));
    }
    return building;
  }

  static String validateRoomStatus(String roomStatus) {
    if (roomStatus == null) {
      return null;
    }
    if (!VALID_ROOM_STATUSES.contains(roomStatus)) {
      throw new InvalidRequestException(
          List.of(
              new ApiError.FieldError(
                  "roomStatus",
                  "INVALID_VALUE",
                  "Must be one of Available, UnderMaintenance, Inactive.")));
    }
    return switch (roomStatus) {
      case "Available" -> "AVAILABLE";
      case "UnderMaintenance" -> "UNDER_MAINTENANCE";
      case "Inactive" -> "INACTIVE";
      default -> throw new IllegalArgumentException("Unexpected validated status");
    };
  }
}
