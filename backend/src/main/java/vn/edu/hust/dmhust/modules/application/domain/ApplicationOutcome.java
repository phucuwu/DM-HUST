package vn.edu.hust.dmhust.modules.application.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * One review or appeal outcome for 2.08 (contracts/notification-producer.md §3). It names the
 * record and its owner, never a reason or a score.
 *
 * @param recordId the application or the appeal, the same id its audit rows target
 * @param recordedAt the recorded decision time
 */
public record ApplicationOutcome(
    UUID eventId, Kind kind, UUID studentAccountId, UUID recordId, Instant recordedAt) {

  /** The outcome kinds, with the record each one is about. */
  public enum Kind {
    APPLICATION_APPROVED("APPLICATION"),
    APPLICATION_REJECTED("APPLICATION"),
    APPEAL_DECIDED("APPEAL");

    private final String recordType;

    Kind(String recordType) {
      this.recordType = recordType;
    }

    public String recordType() {
      return recordType;
    }
  }

  public ApplicationOutcome {
    Objects.requireNonNull(eventId, "eventId");
    Objects.requireNonNull(kind, "kind");
    Objects.requireNonNull(studentAccountId, "studentAccountId");
    Objects.requireNonNull(recordId, "recordId");
    Objects.requireNonNull(recordedAt, "recordedAt");
  }

  /** The outcome of an ordinary review or of the automatic rejection. */
  // TRACE: US-S2-F13-009 AC-S2-F13-009-04
  public static ApplicationOutcome reviewed(Application application, ReviewDecision review) {
    return new ApplicationOutcome(
        UUID.randomUUID(),
        review.result() == ReviewResult.APPROVED
            ? Kind.APPLICATION_APPROVED
            : Kind.APPLICATION_REJECTED,
        application.studentAccountId(),
        application.id(),
        review.decidedAt());
  }

  /** The outcome of an appeal, upheld or dismissed. */
  // TRACE: US-S2-F13-009 AC-S2-F13-009-04
  public static ApplicationOutcome appealDecided(Application application, Appeal appeal) {
    return new ApplicationOutcome(
        UUID.randomUUID(),
        Kind.APPEAL_DECIDED,
        application.studentAccountId(),
        appeal.id(),
        appeal.decidedAt());
  }
}
