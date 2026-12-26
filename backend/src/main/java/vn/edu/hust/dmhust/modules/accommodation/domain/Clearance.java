package vn.edu.hust.dmhust.modules.accommodation.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * The administrative clearance of a stay (data-model §3). The final checkout opens it PENDING,
 * whatever the student owes; only the evaluation of Finance results can finalize it (S5).
 */
public record Clearance(
    UUID id,
    UUID stayId,
    UUID departureEventId,
    Status status,
    Instant openedAt,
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
    return new Clearance(id, stayId, departureEventId, Status.PENDING, openedAt, null, null);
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
        Objects.requireNonNull(at, "at"),
        Objects.requireNonNull(reason, "reason"));
  }
}
