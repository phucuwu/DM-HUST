package vn.edu.hust.dmhust.modules.finance.application.clearance;

import java.math.BigInteger;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.finance.application.port.read.FinancialReadinessReadRepository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.FinancialReadinessSourceRow.MonthRow;
import vn.edu.hust.dmhust.modules.finance.contract.BalanceFilter;
import vn.edu.hust.dmhust.modules.finance.contract.BalancePage;
import vn.edu.hust.dmhust.modules.finance.contract.BalanceReference;
import vn.edu.hust.dmhust.modules.finance.contract.PostedBalanceQuery;
import vn.edu.hust.dmhust.modules.finance.contract.ReadinessBlock;
import vn.edu.hust.dmhust.modules.finance.domain.FinalChargePolicy;
import vn.edu.hust.dmhust.modules.finance.domain.FinancialReadinessPolicy;

/**
 * Composes C's own readiness inputs (C-10): positive posted debt over every invoice of the student
 * at the reference, including invoices not yet due, and final results for an explicit set of
 * required months. {@link ReadStayFinancialReadinessHandler}, the published query, derives the
 * months from D's residency facts for the stay and calls this class; it is not a bean of its own.
 *
 * <p>Lock-free reads in the caller's transaction; nothing is written. The debt is read at the
 * reference first, then one later statement reads the month results and the student's latest
 * finance revision. Any change to the student committed after the reference revision, or inside it
 * but posted after the reference timestamp (which the balance read excludes), therefore shows as
 * {@code STALE_REFERENCE}, so a stale reference can never read as debt-free.
 */
public final class ReadFinancialReadinessHandler {
  private final PostedBalanceQuery balances;
  private final FinancialReadinessReadRepository sources;
  private final FinalChargePolicy finalCharges = new FinalChargePolicy();
  private final FinancialReadinessPolicy readiness = new FinancialReadinessPolicy();

  public ReadFinancialReadinessHandler(
      PostedBalanceQuery balances, FinancialReadinessReadRepository sources) {
    this.balances = Objects.requireNonNull(balances);
    this.sources = Objects.requireNonNull(sources);
  }

  // TRACE: US-S2-F15-009 AC-S2-F15-009-01 AC-S2-F15-009-02 AC-S2-F15-009-03 AC-S2-F15-009-04
  public FinancialReadinessResult evaluate(
      UUID studentAccountId, Set<LocalDate> requiredMonths, BalanceReference reference) {
    Objects.requireNonNull(studentAccountId);
    Objects.requireNonNull(reference);
    var months = Set.copyOf(requiredMonths);
    FinalChargePolicy.requireScope(months);

    // Totals cover the whole filter, so one row is enough: every invoice of the student, any
    // month and status, each invoice's positive balance summed before credits.
    BalancePage page =
        balances.readAt(
            reference,
            new BalanceFilter(
                Optional.of(Set.of(studentAccountId)),
                Optional.empty(),
                Optional.empty(),
                BalanceFilter.Status.ALL),
            Optional.empty(),
            1);
    Optional<BigInteger> debt =
        page.totals().complete()
            ? Optional.of(page.totals().positiveOutstanding())
            : Optional.empty();

    var source =
        sources.read(studentAccountId, months, reference.ledgerRevision(), reference.asOf());
    var result =
        finalCharges.evaluate(
            months, source.months().stream().map(ReadFinancialReadinessHandler::month).toList());

    var reasons = EnumSet.noneOf(FinancialReadinessResult.IncompleteReason.class);
    if (debt.isEmpty()) reasons.add(FinancialReadinessResult.IncompleteReason.BALANCE_INCOMPLETE);
    if (source.studentLatestRevision() > reference.ledgerRevision()
        || source.studentChangedAfterReferenceTime())
      reasons.add(FinancialReadinessResult.IncompleteReason.STALE_REFERENCE);
    if (!result.inconsistent().isEmpty())
      reasons.add(FinancialReadinessResult.IncompleteReason.INCONSISTENT_RESULT);
    boolean sourceComplete = reasons.isEmpty();
    boolean stale = reasons.contains(FinancialReadinessResult.IncompleteReason.STALE_REFERENCE);
    // A stale cut proves nothing about current debt, either way.
    Optional<BigInteger> knownDebt = stale ? Optional.empty() : debt;
    var verdict = readiness.evaluate(knownDebt, sourceComplete, result.complete());
    var blocks = EnumSet.noneOf(ReadinessBlock.class);
    verdict.blockingCategories().forEach(b -> blocks.add(ReadinessBlock.valueOf(b.name())));
    return new FinancialReadinessResult(
        studentAccountId,
        knownDebt.map(d -> d.signum() > 0),
        sourceComplete,
        result.complete(),
        blocks,
        reference,
        source.studentRevisionAtReference(),
        result.unresolved(),
        reasons);
  }

  private static FinalChargePolicy.Month month(MonthRow row) {
    FinalChargePolicy.State state;
    try {
      state = FinalChargePolicy.State.valueOf(row.state());
    } catch (IllegalArgumentException e) {
      throw new IllegalStateException("Unknown month-result state", e);
    }
    return new FinalChargePolicy.Month(
        row.billingMonth(), state, row.hasOriginalInvoice(), row.currentRevision());
  }
}
