package vn.edu.hust.dmhust.modules.finance.contract;

import java.math.BigInteger;
import java.util.Objects;

/**
 * Known original metadata and positive/credit sums of reconciled rows, not a final partial total.
 */
public record KnownBalanceTotals(
    BigInteger originalTotal, BigInteger positiveOutstanding, BigInteger credit) {
  public KnownBalanceTotals {
    Objects.requireNonNull(originalTotal);
    Objects.requireNonNull(positiveOutstanding);
    Objects.requireNonNull(credit);
    if (originalTotal.signum() < 0 || positiveOutstanding.signum() < 0 || credit.signum() < 0)
      throw new IllegalArgumentException("Negative known totals");
  }
}
