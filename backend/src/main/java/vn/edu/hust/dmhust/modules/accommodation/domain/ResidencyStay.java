package vn.edu.hust.dmhust.modules.accommodation.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * One stay: the chain of assignments joined by transfers and continuations, from the first arrival
 * to the final departure (data-model §3). The revision grows with every residency event of the
 * stay.
 */
public record ResidencyStay(
    UUID id, UUID studentAccountId, long revision, Instant openedAt, Instant closedAt) {

  public ResidencyStay {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(studentAccountId, "studentAccountId");
    Objects.requireNonNull(openedAt, "openedAt");
  }

  /** A stay before its first event, which takes it to revision 1. */
  public static ResidencyStay open(UUID id, UUID studentAccountId, Instant arrival) {
    return new ResidencyStay(id, studentAccountId, 0, arrival, null);
  }

  /** The stay after {@code events} more residency events. */
  public ResidencyStay advance(int events) {
    return new ResidencyStay(id, studentAccountId, revision + events, openedAt, closedAt);
  }

  /** The stay with its first arrival corrected. */
  // TRACE: US-S2-F14-007 AC-S2-F14-007-01
  public ResidencyStay openedFrom(Instant arrival) {
    return new ResidencyStay(id, studentAccountId, revision, arrival, closedAt);
  }

  /** The stay open again: its final departure was reversed. */
  // TRACE: US-S2-F14-007 AC-S2-F14-007-04
  public ResidencyStay reopen() {
    return new ResidencyStay(id, studentAccountId, revision, openedAt, null);
  }

  /** The stay ended by the final departure. */
  // TRACE: US-S2-F14-006 AC-S2-F14-006-01
  public ResidencyStay close(Instant departure) {
    return new ResidencyStay(
        id, studentAccountId, revision, openedAt, Objects.requireNonNull(departure, "departure"));
  }
}
