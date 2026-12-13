package vn.edu.hust.dmhust.modules.finance.domain;

import java.math.BigInteger;
import java.util.*;

/**
 * Corrected charges are compared to posted charges, never to net debt or another invoice's credit.
 */
public final class ChargeAdjustmentPolicy {
  public record Proposal(
      UUID invoiceId, BigInteger previousCharges, BigInteger correctedCharges, BigInteger delta) {
    public Proposal {
      Objects.requireNonNull(invoiceId);
      ExactMoney.unsigned(previousCharges);
      ExactMoney.unsigned(correctedCharges);
      if (!correctedCharges.subtract(previousCharges).equals(delta))
        throw new IllegalArgumentException("Inconsistent correction delta");
    }
  }

  // TRACE: US-S2-F15-007 AC-S2-F15-007-01 AC-S2-F15-007-02 BR-RT-03
  public Proposal propose(
      UUID invoiceId, BigInteger correctedCharges, PostedBalancePolicy.Snapshot snapshot) {
    Objects.requireNonNull(invoiceId);
    ExactMoney.unsigned(correctedCharges);
    if (!snapshot.complete() || snapshot.positiveDebt().isEmpty() || snapshot.credit().isEmpty())
      throw new IllegalStateException("Complete authoritative posted charges required");
    var ids = new HashSet<UUID>();
    BigInteger debt = BigInteger.ZERO, credit = BigInteger.ZERO;
    PostedBalancePolicy.Balance selected = null;
    for (var balance : snapshot.knownBalances()) {
      if (!ids.add(balance.invoiceId())) throw new IllegalStateException("Repeated invoice basis");
      try {
        ExactMoney.unsigned(balance.adjustedCharges());
        ExactMoney.unsigned(balance.netReceipts());
        ExactMoney.unsigned(balance.outstanding());
        ExactMoney.unsigned(balance.credit());
      } catch (IllegalArgumentException invalid) {
        throw new IllegalStateException("Invalid authoritative invoice basis", invalid);
      }
      var net = balance.adjustedCharges().subtract(balance.netReceipts());
      if (!net.max(BigInteger.ZERO).equals(balance.outstanding())
          || !net.negate().max(BigInteger.ZERO).equals(balance.credit()))
        throw new IllegalStateException("Unreconciled authoritative invoice basis");
      debt = debt.add(balance.outstanding());
      credit = credit.add(balance.credit());
      if (balance.invoiceId().equals(invoiceId)) selected = balance;
    }
    if (!debt.equals(snapshot.positiveDebt().orElseThrow())
        || !credit.equals(snapshot.credit().orElseThrow()))
      throw new IllegalStateException("Unreconciled authoritative totals");
    if (selected == null) throw new NoSuchElementException("Issued invoice basis not found");
    return new Proposal(
        invoiceId,
        selected.adjustedCharges(),
        correctedCharges,
        correctedCharges.subtract(selected.adjustedCharges()));
  }
}
