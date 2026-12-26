package vn.edu.hust.dmhust.modules.accommodation.api.response;

import vn.edu.hust.dmhust.modules.accommodation.application.residency.TransferResult;

/** T-6 answer: the assignment the move ended and the one it created. */
public record TransferResponse(RoomAssignmentResponse closed, RoomAssignmentResponse created) {

  public static TransferResponse from(TransferResult result) {
    return new TransferResponse(
        RoomAssignmentResponse.from(result.closed()),
        RoomAssignmentResponse.from(result.created()));
  }
}
