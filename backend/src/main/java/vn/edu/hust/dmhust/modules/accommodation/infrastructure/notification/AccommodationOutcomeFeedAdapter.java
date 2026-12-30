package vn.edu.hust.dmhust.modules.accommodation.infrastructure.notification;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;
import vn.edu.hust.dmhust.modules.accommodation.application.AccommodationAudit;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.AssignmentOutcomeReadRepository;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.AssignmentOutcomeRow;
import vn.edu.hust.dmhust.modules.notification.contract.AccommodationOutcomeFeed;
import vn.edu.hust.dmhust.modules.notification.contract.OutcomeEvent;
import vn.edu.hust.dmhust.modules.notification.contract.OutcomePage;

/**
 * 2.05's outcomes for 2.08 (S2-F17 contracts N-01, N-02; S2-F14 contract C-11), delegated to A by
 * S2-F17 record 22 D-2 and specified by S2-F14 record 26 Q13-A-2 and Q13-A-3:
 *
 * <ul>
 *   <li>{@code ALLOCATED}, {@code TRANSFERRED}, {@code CANCELLED} and {@code CANCELLATION_DECIDED}
 *       become {@code ROOM_ALLOCATED}, {@code ROOM_TRANSFERRED}, {@code ASSIGNMENT_CANCELLED} and
 *       {@code CANCELLATION_REQUEST_DECIDED}; the other five types are not sent;
 *   <li>the link is {@code ROOM_ASSIGNMENT} with the assignment id, or {@code CANCELLATION_REQUEST}
 *       with the request id for a decision. A move links to its {@code RESIDENCY_EVENT}, the
 *       transfer event its outcome and its {@code ROOM_TRANSFERRED} audit entry are both about
 *       (S2-F17 record 34, {@code backend/docs/reviews/sprint2/34-approval-record-s2-f17.md}). An
 *       approved request is one {@code CANCELLATION_DECIDED} row (DR-30), so one notice covers the
 *       decision and the cancelled assignment.
 * </ul>
 *
 * <p>A snapshot read of {@code assignment_outcome} that takes no lock: a 2.05 command never waits
 * for 2.08. The page's highest position is the last row read, sent or not, so a consumer moves past
 * the types that are not sent.
 */
@Component
public class AccommodationOutcomeFeedAdapter implements AccommodationOutcomeFeed {

  /** 2.05's outcome types that 2.08 notifies, with the notice kind of each (Q13-A-2). */
  private static final Map<String, String> KINDS =
      Map.of(
          "ALLOCATED", "ROOM_ALLOCATED",
          "TRANSFERRED", "ROOM_TRANSFERRED",
          "CANCELLED", "ASSIGNMENT_CANCELLED",
          "CANCELLATION_DECIDED", "CANCELLATION_REQUEST_DECIDED");

  private static final String TRANSFERRED = "TRANSFERRED";

  private final AssignmentOutcomeReadRepository outcomes;

  public AccommodationOutcomeFeedAdapter(AssignmentOutcomeReadRepository outcomes) {
    this.outcomes = outcomes;
  }

  // TRACE: US-S2-F14-009 AC-S2-F14-009-04
  // TRACE: US-S2-F17-001 AC-S2-F17-001-01 AC-S2-F17-001-06
  @Override
  public OutcomePage readAfter(long position, int limit) {
    if (position < 0 || limit < 1) {
      throw new IllegalArgumentException(
          "position must not be negative and limit must be positive");
    }
    List<AssignmentOutcomeRow> rows = outcomes.readAfter(position, limit);
    List<OutcomeEvent> events =
        rows.stream()
            .map(AccommodationOutcomeFeedAdapter::event)
            .flatMap(Optional::stream)
            .toList();
    return new OutcomePage(events, rows.isEmpty() ? position : rows.getLast().sequence());
  }

  private static Optional<OutcomeEvent> event(AssignmentOutcomeRow row) {
    String kind = KINDS.get(row.outcomeType());
    if (kind == null) {
      return Optional.empty();
    }
    return Optional.of(
        new OutcomeEvent(
            row.sequence(),
            row.eventId().toString(),
            kind,
            row.studentAccountId(),
            linkType(row),
            linkRef(row).toString(),
            row.recordedAt(),
            Optional.empty()));
  }

  /** The record a notice of {@code row} links to (Q13-A-3; record 34 for a move). */
  // TRACE: US-S2-F17-008 AC-S2-F17-008-06
  private static String linkType(AssignmentOutcomeRow row) {
    if (row.cancellationRequestId() != null) {
      return AccommodationAudit.TARGET_REQUEST;
    }
    return TRANSFERRED.equals(row.outcomeType())
        ? AccommodationAudit.TARGET_EVENT
        : AccommodationAudit.TARGET_ASSIGNMENT;
  }

  private static UUID linkRef(AssignmentOutcomeRow row) {
    if (row.cancellationRequestId() != null) {
      return row.cancellationRequestId();
    }
    return TRANSFERRED.equals(row.outcomeType()) ? row.eventId() : row.assignmentId();
  }
}
