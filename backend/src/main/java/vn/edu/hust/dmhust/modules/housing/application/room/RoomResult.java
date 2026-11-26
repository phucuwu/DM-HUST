package vn.edu.hust.dmhust.modules.housing.application.room;

import java.util.UUID;
import vn.edu.hust.dmhust.modules.housing.application.port.read.RoomRow;
import vn.edu.hust.dmhust.modules.housing.domain.RoomStatus;

public record RoomResult(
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
    Long monthlyRent,
    long version) {

  public static RoomResult from(RoomRow row) {
    return new RoomResult(
        row.id(),
        row.buildingId(),
        row.buildingCode(),
        row.floor(),
        row.roomNumber(),
        row.status(),
        row.roomTypeId(),
        row.roomTypeName(),
        row.capacityVersion(),
        row.bedCapacity(),
        row.monthlyRent(),
        row.version());
  }
}
