package vn.edu.hust.dmhust.modules.finance.domain;

import java.math.*;
import java.time.*;
import java.util.*;

/** Reconciles supplied immutable verified postings; it does not act as a receipt/source adapter. */
public final class PostedBalancePolicy {
  public enum Kind {
    ORIGINAL,
    ADJUSTMENT,
    RECEIPT,
    REVERSAL
  }

  public record Event(
      UUID id, UUID invoiceId, Kind kind, BigInteger amount, Instant postedAt, long revision) {
    public Event {
      Objects.requireNonNull(id);
      Objects.requireNonNull(invoiceId);
      Objects.requireNonNull(kind);
      Objects.requireNonNull(amount);
      Objects.requireNonNull(postedAt);
      ExactMoney.unsigned(amount.abs());
      if (kind != Kind.ADJUSTMENT && amount.signum() < 0)
        throw new IllegalArgumentException("Negative unsigned posting");
      if (revision < 1) throw new IllegalArgumentException("Invalid posting revision");
    }
  }

  public record Reference(Instant asOf, long revision) {
    public Reference {
      Objects.requireNonNull(asOf);
      if (revision < 0) throw new IllegalArgumentException("Negative reference revision");
    }
  }

  public record Balance(
      UUID invoiceId,
      BigInteger adjustedCharges,
      BigInteger netReceipts,
      BigInteger outstanding,
      BigInteger credit) {}

  /** knownBalances are partial diagnostics when incomplete; authoritative totals are absent. */
  public record Snapshot(
      boolean complete,
      List<Balance> knownBalances,
      Optional<BigInteger> positiveDebt,
      Optional<BigInteger> credit) {
    public Snapshot {
      knownBalances = List.copyOf(knownBalances);
      Objects.requireNonNull(positiveDebt);
      Objects.requireNonNull(credit);
    }
  }

  // TRACE: US-S2-F15-008 AC-S2-F15-008-01 BR-S2-PAY-02
  // TRACE: US-S2-F15-008 AC-S2-F15-008-02
  // TRACE: US-S2-F15-008 AC-S2-F15-008-03
  // TRACE: US-S2-F15-008 AC-S2-F15-008-04
  // TRACE: US-S2-F15-009 AC-S2-F15-009-01 AC-S2-F15-009-02
  public Snapshot calculate(List<Event> events, Reference reference, boolean sourceComplete) {
    Objects.requireNonNull(reference);
    var unique = new HashMap<UUID, Event>();
    for (Event event : List.copyOf(events)) {
      var old = unique.putIfAbsent(event.id(), event);
      if (old != null && !old.equals(event))
        throw new IllegalArgumentException("Conflicting immutable event identity");
    }
    var grouped = new TreeMap<UUID, List<Event>>(UtilitySharePolicy.STUDENT_ORDER);
    for (Event event : unique.values())
      if (event.revision() <= reference.revision() && !event.postedAt().isAfter(reference.asOf()))
        grouped.computeIfAbsent(event.invoiceId(), ignored -> new ArrayList<>()).add(event);
    var balances = new ArrayList<Balance>();
    BigInteger debt = BigInteger.ZERO, credit = BigInteger.ZERO;
    for (var entry : grouped.entrySet()) {
      BigInteger charges = BigInteger.ZERO, receipts = BigInteger.ZERO;
      int originals = 0;
      for (Event event : entry.getValue())
        switch (event.kind()) {
          case ORIGINAL -> {
            originals++;
            charges = charges.add(event.amount());
          }
          case ADJUSTMENT -> charges = charges.add(event.amount());
          case RECEIPT -> receipts = receipts.add(event.amount());
          case REVERSAL -> receipts = receipts.subtract(event.amount());
        }
      if (originals != 1) {
        if (!sourceComplete && originals == 0) continue;
        throw new IllegalArgumentException("Invoice requires exactly one original");
      }
      ExactMoney.unsigned(charges);
      ExactMoney.unsigned(receipts);
      BigInteger delta = charges.subtract(receipts);
      BigInteger positive = delta.max(BigInteger.ZERO),
          excess = delta.negate().max(BigInteger.ZERO);
      balances.add(new Balance(entry.getKey(), charges, receipts, positive, excess));
      debt = debt.add(positive);
      credit = credit.add(excess);
    }
    return new Snapshot(
        sourceComplete,
        balances,
        sourceComplete ? Optional.of(debt) : Optional.empty(),
        sourceComplete ? Optional.of(credit) : Optional.empty());
  }
}
