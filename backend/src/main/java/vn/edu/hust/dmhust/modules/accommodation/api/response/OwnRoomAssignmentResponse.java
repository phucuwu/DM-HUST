package vn.edu.hust.dmhust.modules.accommodation.api.response;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.accommodation.application.roomassignment.OwnRoomAssignmentResult;

/** {@code OwnRoomAssignment} of http-api.md v1, with the room label corrected by record 16. */
public record OwnRoomAssignmentResponse(
    UUID id,
    String status,
    RoomLabelResponse room,
    LocalDate startDate,
    LocalDate expectedEndDate,
    boolean upcoming,
    Instant checkedInAt,
    Instant checkedOutAt,
    Instant cancelledAt,
    List<OwnCancellationRequestResponse> cancellationRequests) {

  public OwnRoomAssignmentResponse {
    cancellationRequests = List.copyOf(cancellationRequests);
  }

  public static OwnRoomAssignmentResponse from(OwnRoomAssignmentResult result) {
    var row = result.assignment();
    return new OwnRoomAssignmentResponse(
        row.id(),
        row.status().name(),
        RoomLabelResponse.from(result.room()),
        row.startDate(),
        row.expectedEndDate(),
        result.upcoming(),
        row.checkedInAt(),
        row.checkedOutAt(),
        row.cancelledAt(),
        result.cancellationRequests().stream().map(OwnCancellationRequestResponse::from).toList());
  }
}
