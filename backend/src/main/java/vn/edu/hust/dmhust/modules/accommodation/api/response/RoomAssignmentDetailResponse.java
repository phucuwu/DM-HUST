package vn.edu.hust.dmhust.modules.accommodation.api.response;

import java.util.List;
import vn.edu.hust.dmhust.modules.accommodation.application.roomassignment.AssignmentHistoryResult;

/** T-4 answer: an assignment with its residency history and cancellation requests. */
public record RoomAssignmentDetailResponse(
    RoomAssignmentResponse assignment,
    List<ResidencyEventResponse> events,
    List<StaffCancellationRequestResponse> cancellationRequests) {

  public RoomAssignmentDetailResponse {
    events = List.copyOf(events);
    cancellationRequests = List.copyOf(cancellationRequests);
  }

  public static RoomAssignmentDetailResponse from(AssignmentHistoryResult result) {
    return new RoomAssignmentDetailResponse(
        RoomAssignmentResponse.from(result.assignment()),
        result.events().stream().map(ResidencyEventResponse::from).toList(),
        result.cancellationRequests().stream()
            .map(StaffCancellationRequestResponse::from)
            .toList());
  }
}
