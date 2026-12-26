package vn.edu.hust.dmhust.modules.accommodation.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * What one committed command tells the consumers of the feed: references and times only, no reason
 * and no personal data (data-model §3, {@code assignment_outcome}).
 */
public record AssignmentOutcome(
    UUID eventId,
    OutcomeType type,
    UUID assignmentId,
    UUID studentAccountId,
    UUID roomId,
    UUID stayId,
    Long stayRevision,
    UUID cancellationRequestId,
    Decision decision,
    UUID correctsEventId,
    Instant effectiveAt,
    Instant recordedAt) {

  /** The staff decision of a {@link OutcomeType#CANCELLATION_DECIDED} outcome. */
  public enum Decision {
    APPROVED,
    REJECTED
  }

  public AssignmentOutcome {
    Objects.requireNonNull(eventId, "eventId");
    Objects.requireNonNull(type, "type");
    Objects.requireNonNull(assignmentId, "assignmentId");
    Objects.requireNonNull(studentAccountId, "studentAccountId");
    Objects.requireNonNull(roomId, "roomId");
    Objects.requireNonNull(effectiveAt, "effectiveAt");
    Objects.requireNonNull(recordedAt, "recordedAt");
  }

  /** The outcome of {@code event}, which is about {@code assignment}. */
  public static AssignmentOutcome of(
      OutcomeType type, ResidencyEvent event, RoomAssignment assignment) {
    return new AssignmentOutcome(
        event.id(),
        type,
        assignment.id(),
        assignment.studentAccountId(),
        assignment.roomId(),
        event.stayId(),
        event.stayRevision(),
        null,
        null,
        null,
        event.effectiveAt(),
        event.recordedAt());
  }

  /** The outcome of a correction or reversal; it names the outcome of the event it is about. */
  // TRACE: US-S2-F14-007 AC-S2-F14-007-02
  public static AssignmentOutcome amending(
      OutcomeType type, ResidencyEvent event, RoomAssignment assignment) {
    return new AssignmentOutcome(
        event.id(),
        type,
        assignment.id(),
        assignment.studentAccountId(),
        assignment.roomId(),
        event.stayId(),
        event.stayRevision(),
        null,
        null,
        Objects.requireNonNull(event.targetEventId(), "targetEventId"),
        event.effectiveAt(),
        event.recordedAt());
  }

  /**
   * The one outcome of a decided cancellation request, approved or not (DR-30). {@code eventId} is
   * the cancellation's residency event, or a new id when the request was rejected.
   */
  // TRACE: US-S2-F14-004 AC-S2-F14-004-04
  public static AssignmentOutcome decided(
      UUID eventId, CancellationRequest request, RoomAssignment assignment) {
    return new AssignmentOutcome(
        eventId,
        OutcomeType.CANCELLATION_DECIDED,
        assignment.id(),
        assignment.studentAccountId(),
        assignment.roomId(),
        null,
        null,
        request.id(),
        request.status() == CancellationRequestStatus.APPROVED
            ? Decision.APPROVED
            : Decision.REJECTED,
        null,
        request.decidedAt(),
        request.decidedAt());
  }
}
