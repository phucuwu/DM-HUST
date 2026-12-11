package vn.edu.hust.dmhust.modules.accommodation.application.port.read;

import java.time.Instant;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.accommodation.domain.CancellationRequestStatus;

/** A cancellation request as its student sees it: never the reviewer's identity. */
public record CancellationRequestRow(
    UUID id,
    UUID assignmentId,
    CancellationRequestStatus status,
    String reason,
    Instant submittedAt,
    Instant withdrawnAt,
    Instant decidedAt,
    String decisionReason) {}
