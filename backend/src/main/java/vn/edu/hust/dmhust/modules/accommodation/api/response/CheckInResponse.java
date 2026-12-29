package vn.edu.hust.dmhust.modules.accommodation.api.response;

import vn.edu.hust.dmhust.modules.accommodation.application.residency.CheckInResult;

/** T-5 answer; {@code alreadyCompleted} when the same arrival was recorded before. */
public record CheckInResponse(RoomAssignmentResponse assignment, boolean alreadyCompleted) {

  public static CheckInResponse from(CheckInResult result) {
    return new CheckInResponse(
        RoomAssignmentResponse.from(result.assignment()), result.alreadyCompleted());
  }
}
