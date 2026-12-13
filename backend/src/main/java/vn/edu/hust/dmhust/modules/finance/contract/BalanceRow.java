package vn.edu.hust.dmhust.modules.finance.contract;

import java.math.BigInteger;
import java.time.LocalDate;
import java.util.*;
import vn.edu.hust.dmhust.modules.finance.contract.Coverage.SourceProblem;

/** Issued invoice at one reference. Derived authoritative amounts are absent on incomplete rows. */
public record BalanceRow(
    UUID invoiceId,
    String invoiceReference,
    UUID studentAccountId,
    LocalDate billingMonth,
    LocalDate dueDate,
    BigInteger originalTotal,
    BigInteger netAdjustments,
    BigInteger adjustedCharges,
    BigInteger netReceipts,
    BigInteger positiveOutstanding,
    BigInteger credit,
    boolean complete,
    Set<SourceProblem> completenessReasons,
    KnownPostedAmounts knownAmounts,
    BalanceReference reference) {
  public BalanceRow {
    Objects.requireNonNull(invoiceId);
    Objects.requireNonNull(invoiceReference);
    Objects.requireNonNull(studentAccountId);
    Objects.requireNonNull(billingMonth);
    Objects.requireNonNull(dueDate);
    Objects.requireNonNull(originalTotal);
    Objects.requireNonNull(knownAmounts);
    Objects.requireNonNull(reference);
    completenessReasons = Set.copyOf(completenessReasons);
    if (originalTotal.signum() <= 0 || complete != completenessReasons.isEmpty())
      throw new IllegalArgumentException("Inconsistent invoice coverage");
    var amounts =
        Arrays.asList(netAdjustments, adjustedCharges, netReceipts, positiveOutstanding, credit);
    if (complete) {
      if (amounts.stream().anyMatch(Objects::isNull)
          || adjustedCharges.signum() < 0
          || netReceipts.signum() < 0
          || positiveOutstanding.signum() < 0
          || credit.signum() < 0
          || positiveOutstanding.signum() * credit.signum() != 0
          || !originalTotal.add(netAdjustments).equals(adjustedCharges)
          || !adjustedCharges.subtract(netReceipts).equals(positiveOutstanding.subtract(credit)))
        throw new IllegalArgumentException("Unreconciled invoice amounts");
    } else if (amounts.stream().anyMatch(Objects::nonNull))
      throw new IllegalArgumentException("Incomplete invoice has authoritative amounts");
  }

  public InvoiceKey key() {
    return new InvoiceKey(billingMonth, studentAccountId, invoiceId);
  }
}
