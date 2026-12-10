package vn.edu.hust.dmhust.modules.finance.contract;

import java.time.Instant;
import java.util.Objects;

/** Immutable logical committed cut; callers obtain it from captureReadReference. */
public record BalanceReference(Instant asOf, long ledgerRevision, String contractVersion) {
  public BalanceReference {
    Objects.requireNonNull(asOf);
    if (ledgerRevision < 0 || asOf.getNano() % 1000 != 0 || !"v1".equals(contractVersion))
      throw new IllegalArgumentException("Invalid Finance balance reference");
  }

  public BalanceReference(Instant asOf, long revision) {
    this(asOf, revision, "v1");
  }
}
