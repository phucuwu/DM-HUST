package vn.edu.hust.dmhust.modules.housing.api.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.housing.application.room.RoomResult;
import vn.edu.hust.dmhust.modules.housing.domain.RoomStatus;

@Schema(
    name = "Room",
    description =
        "A room. bedCapacity and monthlyRent are derived from its current room type; a room"
            + " stores neither (BR-RM-39).")
public record RoomResponse(
    UUID id,
    UUID buildingId,
    String buildingCode,
    String floor,
    String roomNumber,
    RoomStatus status,
    UUID roomTypeId,
    String roomTypeName,
    Integer capacityVersion,
    Integer bedCapacity,
    @JsonInclude(JsonInclude.Include.NON_NULL) Long monthlyRent,
    long version) {

  public static RoomResponse from(RoomResult value) {
    return new RoomResponse(
        value.id(),
        value.buildingId(),
        value.buildingCode(),
        value.floor(),
        value.roomNumber(),
        value.status(),
        value.roomTypeId(),
        value.roomTypeName(),
        value.capacityVersion(),
        value.bedCapacity(),
        value.monthlyRent(),
        value.version());
  }
}
