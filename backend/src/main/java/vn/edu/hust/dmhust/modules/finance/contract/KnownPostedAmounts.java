package vn.edu.hust.dmhust.modules.finance.contract;

import java.math.BigInteger;
import java.util.Objects;

/** Raw known immutable event sums; diagnostics only when the row is incomplete. */
public record KnownPostedAmounts(
    BigInteger originalPostings, BigInteger netAdjustments, BigInteger netReceipts) {
  public KnownPostedAmounts {
    Objects.requireNonNull(originalPostings);
    Objects.requireNonNull(netAdjustments);
    Objects.requireNonNull(netReceipts);
  }
}
