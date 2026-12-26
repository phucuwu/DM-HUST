package vn.edu.hust.dmhust.modules.accommodation.api.response;

import java.util.List;
import vn.edu.hust.dmhust.modules.accommodation.application.roomassignment.OverstayConflictResult;

/** T-13 item: a room, who stayed past their end, and the reservations that do not fit. */
public record OverstayConflictResponse(
    RoomLabelResponse room,
    List<RoomAssignmentResponse> overstaying,
    List<RoomAssignmentResponse> conflicting) {

  public OverstayConflictResponse {
    overstaying = List.copyOf(overstaying);
    conflicting = List.copyOf(conflicting);
  }

  public static OverstayConflictResponse from(OverstayConflictResult result) {
    return new OverstayConflictResponse(
        RoomLabelResponse.from(result.room()),
        result.overstaying().stream().map(RoomAssignmentResponse::from).toList(),
        result.conflicting().stream().map(RoomAssignmentResponse::from).toList());
  }
}
