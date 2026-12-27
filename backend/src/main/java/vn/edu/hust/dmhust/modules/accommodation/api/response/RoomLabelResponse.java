package vn.edu.hust.dmhust.modules.accommodation.api.response;

import java.util.UUID;
import vn.edu.hust.dmhust.modules.housing.contract.RoomDirectoryQuery;

/** {@code RoomLabel}: floor and room number are strings, as in the housing room API. */
public record RoomLabelResponse(
    UUID roomId, UUID buildingId, String buildingCode, String floor, String roomNumber) {

  static RoomLabelResponse from(RoomDirectoryQuery.RoomLabel label) {
    return new RoomLabelResponse(
        label.roomId(),
        label.buildingId(),
        label.buildingCode(),
        label.floor(),
        label.roomNumber());
  }
}
