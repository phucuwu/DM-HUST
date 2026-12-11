package vn.edu.hust.dmhust.modules.accommodation.api.response;

import java.time.Instant;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.CancellationRequestRow;

/** {@code OwnCancellationRequest} of http-api.md v1: never the reviewer's identity. */
public record OwnCancellationRequestResponse(
    UUID id,
    UUID assignmentId,
    String status,
    String reason,
    Instant submittedAt,
    Instant withdrawnAt,
    Instant decidedAt,
    String decisionReason) {

  public static OwnCancellationRequestResponse from(CancellationRequestRow row) {
    return new OwnCancellationRequestResponse(
        row.id(),
        row.assignmentId(),
        row.status().name(),
        row.reason(),
        row.submittedAt(),
        row.withdrawnAt(),
        row.decidedAt(),
        row.decisionReason());
  }
}
