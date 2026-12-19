package vn.edu.hust.dmhust.modules.finance.domain;

import java.time.Instant;
import java.util.*;

/** Retained immutable cut and authorized context, never cached monetary totals. */
// TRACE: US-S2-F15-008 AC-S2-F15-008-03
public record FinancialReadReference(
    UUID id,
    Instant asOf,
    long ledgerRevision,
    String authorizedContextHash,
    Instant createdAt,
    UUID retainedBySource) {
  public FinancialReadReference {
    Objects.requireNonNull(id);
    Objects.requireNonNull(asOf);
    Objects.requireNonNull(createdAt);
    if (ledgerRevision < 0
        || asOf.getNano() % 1000 != 0
        || createdAt.getNano() % 1000 != 0
        || asOf.isAfter(createdAt)
        || !Objects.requireNonNull(authorizedContextHash).matches("[0-9a-f]{64}"))
      throw new IllegalArgumentException("Invalid retained financial cut");
  }
}
