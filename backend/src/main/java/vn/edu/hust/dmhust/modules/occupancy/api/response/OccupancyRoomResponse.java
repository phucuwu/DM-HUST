package vn.edu.hust.dmhust.modules.occupancy.api.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.occupancy.application.occupancy.OccupancyRoomResult;

public record OccupancyRoomResponse(
    @JsonInclude(JsonInclude.Include.ALWAYS) UUID roomId,
    String building,
    int floor,
    String roomNumber,
    String roomStatus,
    String roomType,
    String typeStatus,
    Integer totalBeds,
    Integer reserved,
    Integer physical,
    Integer freeCapacity,
    Boolean allocatableNow) {

  public static OccupancyRoomResponse from(OccupancyRoomResult room) {
    return new OccupancyRoomResponse(
        room.roomId(),
        room.building(),
        room.floor(),
        room.roomNumber(),
        publicRoomStatus(room.roomStatus()),
        room.roomType(),
        publicTypeStatus(room.typeStatus()),
        room.totalBeds(),
        room.reserved(),
        room.physical(),
        room.freeCapacity(),
        room.allocatableNow());
  }

  private static String publicRoomStatus(String status) {
    if (status == null) {
      return null;
    }
    return switch (status) {
      case "AVAILABLE" -> "Available";
      case "UNDER_MAINTENANCE" -> "UnderMaintenance";
      case "INACTIVE" -> "Inactive";
      default -> status;
    };
  }

  private static String publicTypeStatus(String status) {
    if (status == null) {
      return null;
    }
    return switch (status) {
      case "ACTIVE" -> "Active";
      case "INACTIVE" -> "Inactive";
      default -> status;
    };
  }
}
