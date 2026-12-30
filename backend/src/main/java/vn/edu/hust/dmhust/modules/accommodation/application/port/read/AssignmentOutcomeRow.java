package vn.edu.hust.dmhust.modules.accommodation.application.port.read;

import java.time.Instant;
import java.util.UUID;

/**
 * One row of {@code assignment_outcome}: references and times only, no reason and no personal data.
 *
 * @param cancellationRequestId set only for {@code CANCELLATION_DECIDED}
 */
public record AssignmentOutcomeRow(
    long sequence,
    UUID eventId,
    String outcomeType,
    UUID assignmentId,
    UUID studentAccountId,
    UUID cancellationRequestId,
    Instant recordedAt) {}
