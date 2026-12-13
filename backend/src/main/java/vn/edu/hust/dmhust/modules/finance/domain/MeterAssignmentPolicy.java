package vn.edu.hust.dmhust.modules.finance.domain;

import java.time.Instant;
import java.util.*;

/** Validates temporal cardinalities against remaining assignments under the owning DB guards. */
public final class MeterAssignmentPolicy {
  public record Assignment(
      UUID meterId, UUID roomId, Meter.Utility utility, Instant from, Instant to) {
    public Assignment {
      Objects.requireNonNull(meterId);
      Objects.requireNonNull(roomId);
      Objects.requireNonNull(utility);
      Objects.requireNonNull(from);
      if (to != null && !to.isAfter(from))
        throw new IllegalArgumentException("Empty assignment interval");
    }
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-01
  public void validate(Assignment candidate, List<Assignment> current) {
    Objects.requireNonNull(candidate);
    for (Assignment existing : List.copyOf(current)) {
      boolean overlaps =
          (existing.to() == null || candidate.from().isBefore(existing.to()))
              && (candidate.to() == null || existing.from().isBefore(candidate.to()));
      if (overlaps
          && (existing.meterId().equals(candidate.meterId())
              || (existing.roomId().equals(candidate.roomId())
                  && existing.utility() == candidate.utility())))
        throw new IllegalArgumentException("Overlapping room/meter utility assignment");
    }
  }
}
