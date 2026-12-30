package vn.edu.hust.dmhust.modules.accommodation.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * The administrative clearance of a stay (data-model §3). The final checkout opens it PENDING,
 * whatever the student owes; only the evaluation of Finance results can finalize it. A FINAL
 * clearance never reopens: a later finance change raises a {@link ClearanceReviewItem}.
 *
 * @param evaluation the latest evaluation; null before the first
 */
public record Clearance(
    UUID id,
    UUID stayId,
    UUID departureEventId,
    Status status,
    Instant openedAt,
    ClearanceEvaluation evaluation,
    Instant finalizedAt,
    Instant voidedAt,
    String voidReason) {

  /** The states of a clearance. */
  public enum Status {
    PENDING,
    FINAL,
    VOID
  }

  public Clearance {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(stayId, "stayId");
    Objects.requireNonNull(departureEventId, "departureEventId");
    Objects.requireNonNull(status, "status");
    Objects.requireNonNull(openedAt, "openedAt");
  }

  // TRACE: US-S2-F14-006 AC-S2-F14-006-02
  public static Clearance pending(UUID id, UUID stayId, UUID departureEventId, Instant openedAt) {
    return new Clearance(
        id, stayId, departureEventId, Status.PENDING, openedAt, null, null, null, null);
  }

  /** The PENDING clearance after an evaluation: FINAL when nothing blocks, else still PENDING. */
  // TRACE: US-S2-F14-006 AC-S2-F14-006-02 AC-S2-F14-006-03 AC-S2-F14-006-04
  public Clearance evaluated(ClearanceEvaluation result) {
    if (status != Status.PENDING) {
      throw new IllegalStateException("Only a PENDING clearance is evaluated");
    }
    boolean ready = result.ready();
    return new Clearance(
        id,
        stayId,
        departureEventId,
        ready ? Status.FINAL : Status.PENDING,
        openedAt,
        result,
        ready ? result.evaluatedAt() : null,
        null,
        null);
  }

  /** VOID and kept in history: the departure it is about was reversed. */
  // TRACE: US-S2-F14-007 AC-S2-F14-007-04
  public Clearance voided(Instant at, String reason) {
    return new Clearance(
        id,
        stayId,
        departureEventId,
        Status.VOID,
        openedAt,
        evaluation,
        finalizedAt,
        Objects.requireNonNull(at, "at"),
        Objects.requireNonNull(reason, "reason"));
  }
}
