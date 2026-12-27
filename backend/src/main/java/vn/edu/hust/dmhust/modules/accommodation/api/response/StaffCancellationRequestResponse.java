package vn.edu.hust.dmhust.modules.accommodation.api.response;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.accommodation.application.cancellationrequest.StaffRequestResult;

/** {@code StaffCancellationRequest} of http-api.md: a request with what staff decide on. */
public record StaffCancellationRequestResponse(
    UUID id,
    UUID assignmentId,
    String status,
    String reason,
    Instant submittedAt,
    Instant withdrawnAt,
    Instant decidedAt,
    UUID decidedBy,
    String decisionReason,
    RoomLabelResponse room,
    StudentLabelResponse student,
    LocalDate startDate,
    LocalDate expectedEndDate) {

  public static StaffCancellationRequestResponse from(StaffRequestResult result) {
    var request = result.row().request();
    return new StaffCancellationRequestResponse(
        request.id(),
        request.assignmentId(),
        request.status().name(),
        request.reason(),
        request.submittedAt(),
        request.withdrawnAt(),
        request.decidedAt(),
        request.decidedBy(),
        request.decisionReason(),
        RoomLabelResponse.from(result.room()),
        StudentLabelResponse.from(result.student()),
        result.row().startDate(),
        result.row().expectedEndDate());
  }
}
