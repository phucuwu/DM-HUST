package vn.edu.hust.dmhust.modules.finance.contract;

import java.math.BigInteger;
import java.util.*;

/** Totals over the full filtered set at the cut, independent of the current page/cursor. */
public record BalanceTotals(
    long invoiceCount,
    BigInteger originalTotal,
    BigInteger netAdjustments,
    BigInteger adjustedCharges,
    BigInteger netReceipts,
    BigInteger positiveOutstanding,
    BigInteger credit,
    KnownBalanceTotals knownAmounts,
    boolean complete) {
  public BalanceTotals {
    Objects.requireNonNull(knownAmounts);
    if (invoiceCount < 0) throw new IllegalArgumentException("Invalid invoice count");
    var amounts =
        Arrays.asList(
            originalTotal,
            netAdjustments,
            adjustedCharges,
            netReceipts,
            positiveOutstanding,
            credit);
    if (complete) {
      if (amounts.stream().anyMatch(Objects::isNull)
          || originalTotal.signum() < 0
          || adjustedCharges.signum() < 0
          || netReceipts.signum() < 0
          || positiveOutstanding.signum() < 0
          || credit.signum() < 0
          || !originalTotal.add(netAdjustments).equals(adjustedCharges)
          || !adjustedCharges.subtract(netReceipts).equals(positiveOutstanding.subtract(credit)))
        throw new IllegalArgumentException("Unreconciled totals");
    } else if (amounts.stream().anyMatch(Objects::nonNull))
      throw new IllegalArgumentException("Incomplete set has authoritative totals");
  }
}
