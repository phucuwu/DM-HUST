package vn.edu.hust.dmhust.modules.finance.domain;

import java.time.Instant;
import java.util.*;

/** Immutable origin metadata; does not itself correct an input or change an issued obligation. */
// TRACE: US-S2-F15-002 AC-S2-F15-002-08
public record SourceCorrection(
    UUID id,
    String sourceKind,
    UUID sourceId,
    String previousRevision,
    String correctedRevision,
    UUID evidenceReference,
    String reason,
    UUID actorId,
    Instant recordedAt) {
  // TRACE: US-S2-F15-002 AC-S2-F15-002-08
  public SourceCorrection {
    Objects.requireNonNull(id);
    Objects.requireNonNull(sourceId);
    Objects.requireNonNull(evidenceReference);
    Objects.requireNonNull(actorId);
    Objects.requireNonNull(recordedAt);
    text(sourceKind, 32);
    text(previousRevision, 128);
    text(correctedRevision, 128);
    text(reason, 1000);
    if (previousRevision.equals(correctedRevision) || recordedAt.getNano() % 1000 != 0)
      throw new IllegalArgumentException("Invalid correction revision or timestamp precision");
  }

  private static void text(String value, int bound) {
    if (Objects.requireNonNull(value).isBlank() || value.codePointCount(0, value.length()) > bound)
      throw new IllegalArgumentException("Invalid correction metadata");
  }
}
