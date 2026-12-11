package vn.edu.hust.dmhust.modules.accommodation.api.response;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.accommodation.application.roomassignment.OwnRoomAssignmentResult;
import vn.edu.hust.dmhust.modules.housing.contract.RoomDirectoryQuery;

/** {@code OwnRoomAssignment} of http-api.md v1, with the room label corrected by record 16. */
public record OwnRoomAssignmentResponse(
    UUID id,
    String status,
    Room room,
    LocalDate startDate,
    LocalDate expectedEndDate,
    boolean upcoming,
    Instant checkedInAt,
    Instant checkedOutAt,
    Instant cancelledAt,
    List<OwnCancellationRequestResponse> cancellationRequests) {

  /** {@code RoomLabel}: floor and room number are strings, as in the housing room API. */
  public record Room(
      UUID roomId, UUID buildingId, String buildingCode, String floor, String roomNumber) {

    static Room from(RoomDirectoryQuery.RoomLabel label) {
      return new Room(
          label.roomId(),
          label.buildingId(),
          label.buildingCode(),
          label.floor(),
          label.roomNumber());
    }
  }

  public OwnRoomAssignmentResponse {
    cancellationRequests = List.copyOf(cancellationRequests);
  }

  public static OwnRoomAssignmentResponse from(OwnRoomAssignmentResult result) {
    var row = result.assignment();
    return new OwnRoomAssignmentResponse(
        row.id(),
        row.status().name(),
        Room.from(result.room()),
        row.startDate(),
        row.expectedEndDate(),
        result.upcoming(),
        row.checkedInAt(),
        row.checkedOutAt(),
        row.cancelledAt(),
        result.cancellationRequests().stream().map(OwnCancellationRequestResponse::from).toList());
  }
}
