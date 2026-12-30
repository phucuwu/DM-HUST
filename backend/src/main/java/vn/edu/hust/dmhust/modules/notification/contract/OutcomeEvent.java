package vn.edu.hust.dmhust.modules.notification.contract;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * One recorded outcome as 2.08 reads it (S2-F17 contract N-01, N-02). It carries no amount, reason
 * or other detail: a notice names only the action, the reference and the next step.
 *
 * @param position ascending in the producer's commit order (S2-F14 record 26 Q13-A-2)
 * @param eventId unique within the producer
 * @param kind the outcome kind, for example {@code APPLICATION_REJECTED}
 * @param studentAccountId the owner of the record
 * @param recordType the link target type
 * @param recordRef the link target reference
 * @param recordedAt when the producer recorded the outcome
 * @param correctsEventId for a correction, the event it corrects
 */
public record OutcomeEvent(
    long position,
    String eventId,
    String kind,
    UUID studentAccountId,
    String recordType,
    String recordRef,
    Instant recordedAt,
    Optional<String> correctsEventId) {

  public OutcomeEvent {
    Objects.requireNonNull(eventId, "eventId");
    Objects.requireNonNull(kind, "kind");
    Objects.requireNonNull(studentAccountId, "studentAccountId");
    Objects.requireNonNull(recordType, "recordType");
    Objects.requireNonNull(recordRef, "recordRef");
    Objects.requireNonNull(recordedAt, "recordedAt");
    Objects.requireNonNull(correctsEventId, "correctsEventId");
  }
}
