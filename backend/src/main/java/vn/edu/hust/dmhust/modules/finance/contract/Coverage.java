package vn.edu.hust.dmhust.modules.finance.contract;

import java.time.Instant;
import java.util.*;

/** Source coverage for one requested identifier and half-open period in the v1 offer. */
public record Coverage(
    boolean complete, Set<SourceProblem> reasons, Instant from, Instant toExclusive) {
  public enum SourceProblem {
    UNAVAILABLE,
    MISSING,
    REVISION_MISMATCH,
    INCONSISTENT
  }

  public Coverage {
    reasons = Set.copyOf(reasons);
    Objects.requireNonNull(from);
    if (!toExclusive.isAfter(from) || complete != reasons.isEmpty())
      throw new IllegalArgumentException("Inconsistent coverage");
  }
}
