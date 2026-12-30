package vn.edu.hust.dmhust.modules.notification.support;

import java.math.BigInteger;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.finance.contract.BalanceFilter;
import vn.edu.hust.dmhust.modules.finance.contract.BalancePage;
import vn.edu.hust.dmhust.modules.finance.contract.BalanceReference;
import vn.edu.hust.dmhust.modules.finance.contract.BalanceRow;
import vn.edu.hust.dmhust.modules.finance.contract.BalanceSlice;
import vn.edu.hust.dmhust.modules.finance.contract.BalanceTotals;
import vn.edu.hust.dmhust.modules.finance.contract.Coverage.SourceProblem;
import vn.edu.hust.dmhust.modules.finance.contract.InvoiceKey;
import vn.edu.hust.dmhust.modules.finance.contract.KnownBalanceTotals;
import vn.edu.hust.dmhust.modules.finance.contract.KnownPostedAmounts;
import vn.edu.hust.dmhust.modules.finance.contract.PostedBalanceQuery;

/**
 * Test-scope double of C's {@code PostedBalanceQuery} v1 (S2-F17 T025), never in a production
 * profile. It keeps synthetic issued invoices with adjustment, receipt and reversal postings, each
 * with a posting time and a ledger revision, and answers at a reference with C's contract types,
 * whose constructors check that every complete row and total reconciles. Completeness follows Q24:
 * an invoice marked incomplete has no derived amounts, and a set holding one has no final totals.
 *
 * <p>Unlike C's ledger it accepts a posting time earlier than an earlier posting, so a test can
 * change the result at a past reference (AC-S2-F17-007-02), and it can skew its totals so that they
 * do not match its rows (AC-S2-F17-006-05, 006-06).
 */
public class FakePostedBalanceQuery implements PostedBalanceQuery {

  private enum Kind {
    ADJUSTMENT,
    RECEIPT,
    REVERSAL
  }

  private record Event(Kind kind, BigInteger amount, Instant postedAt, long revision) {}

  private static final class Invoice {
    final UUID id;
    final String reference;
    final UUID student;
    final LocalDate month;
    final LocalDate due;
    final BigInteger original;
    final Instant issuedAt;
    final long issuedRevision;
    final List<Event> events = new ArrayList<>();
    final Set<SourceProblem> problems = EnumSet.noneOf(SourceProblem.class);

    Invoice(
        UUID id,
        String reference,
        UUID student,
        LocalDate month,
        LocalDate due,
        BigInteger original,
        Instant issuedAt,
        long issuedRevision) {
      this.id = id;
      this.reference = reference;
      this.student = student;
      this.month = month;
      this.due = due;
      this.original = original;
      this.issuedAt = issuedAt;
      this.issuedRevision = issuedRevision;
    }
  }

  private final Map<UUID, Invoice> invoices = new LinkedHashMap<>();
  private long revision;
  private boolean skewTotals;

  /** Forgets every invoice. */
  public synchronized void reset() {
    invoices.clear();
    skewTotals = false;
  }

  /** Issues an invoice with its original charges and returns its id. */
  public synchronized UUID issue(
      String reference,
      UUID student,
      YearMonth billingMonth,
      LocalDate dueDate,
      long originalCharges,
      Instant issuedAt) {
    return issue(
        reference, student, billingMonth, dueDate, BigInteger.valueOf(originalCharges), issuedAt);
  }

  /** Issues an invoice whose original charges may exceed a {@code long}, as 2.06 allows. */
  public synchronized UUID issue(
      String reference,
      UUID student,
      YearMonth billingMonth,
      LocalDate dueDate,
      BigInteger originalCharges,
      Instant issuedAt) {
    UUID id = UUID.randomUUID();
    invoices.put(
        id,
        new Invoice(
            id,
            reference,
            student,
            billingMonth.atDay(1),
            dueDate,
            originalCharges,
            issuedAt,
            ++revision));
    return id;
  }

  /** Posts a net adjustment, positive or negative. */
  public synchronized void adjust(UUID invoice, long amount, Instant postedAt) {
    post(invoice, Kind.ADJUSTMENT, amount, postedAt);
  }

  /** Posts a confirmed receipt. A Pending, rejected or withdrawn claim is never posted. */
  public synchronized void receive(UUID invoice, long amount, Instant postedAt) {
    post(invoice, Kind.RECEIPT, amount, postedAt);
  }

  /** Posts the reversal of a confirmed receipt. */
  public synchronized void reverse(UUID invoice, long amount, Instant postedAt) {
    post(invoice, Kind.REVERSAL, amount, postedAt);
  }

  /** Makes the invoice's balance incomplete for {@code problem}. */
  public synchronized void markIncomplete(UUID invoice, SourceProblem problem) {
    invoices.get(invoice).problems.add(problem);
  }

  /** Clears every source problem of the invoice: its facts are complete again. */
  public synchronized void markComplete(UUID invoice) {
    invoices.get(invoice).problems.clear();
  }

  /** Makes the totals disagree with the rows (an unreconciled source). */
  public synchronized void skewTotals(boolean skew) {
    this.skewTotals = skew;
  }

  /** The 2.06 balance of one invoice at {@code reference}: outstanding minus credit. */
  public synchronized BigInteger balance(UUID invoice, Instant reference) {
    Invoice i = invoices.get(invoice);
    BigInteger[] a = amounts(i, new BalanceReference(reference, revision));
    return a[1].subtract(a[2]);
  }

  private void post(UUID invoice, Kind kind, long amount, Instant postedAt) {
    invoices
        .get(invoice)
        .events
        .add(new Event(kind, BigInteger.valueOf(amount), postedAt, ++revision));
  }

  @Override
  public synchronized BalanceReference captureReadReference(Instant asOf) {
    return new BalanceReference(asOf.truncatedTo(ChronoUnit.MICROS), revision);
  }

  @Override
  public synchronized BalancePage readAt(
      BalanceReference reference, BalanceFilter filter, Optional<InvoiceKey> after, int limit) {
    return readReportAt(reference, filter, after, limit);
  }

  @Override
  public synchronized BalancePage readReportAt(
      BalanceReference reference, BalanceFilter filter, Optional<InvoiceKey> after, int limit) {
    return read(reference, filter, after, limit, Optional.empty());
  }

  /**
   * C's (c): invoices due on {@code date} that are OUTSTANDING, plus incomplete ones, as {@code
   * PostedBalanceQueryAdapter#dueOn} reads them (S2-F17 T130). A Pending payment claim is not a
   * posting, so it never changes these rows.
   */
  @Override
  public synchronized BalancePage dueOn(
      LocalDate date, BalanceReference reference, Optional<InvoiceKey> after, int limit) {
    return read(reference, BalanceFilter.outstanding(), after, limit, Optional.of(date));
  }

  /** C's (d): the first overdue day of an invoice is the day after its due date (2.06). */
  @Override
  public synchronized BalancePage firstOverdueOn(
      LocalDate date, BalanceReference reference, Optional<InvoiceKey> after, int limit) {
    return dueOn(date.minusDays(1), reference, after, limit);
  }

  @Override
  public synchronized BalanceSlice dueRowsOn(
      LocalDate date, BalanceReference reference, Optional<InvoiceKey> after, int limit) {
    BalancePage page = dueOn(date, reference, after, limit);
    return new BalanceSlice(page.rows(), page.reference(), page.nextKey());
  }

  @Override
  public synchronized BalanceSlice firstOverdueRowsOn(
      LocalDate date, BalanceReference reference, Optional<InvoiceKey> after, int limit) {
    return dueRowsOn(date.minusDays(1), reference, after, limit);
  }

  private BalancePage read(
      BalanceReference reference,
      BalanceFilter filter,
      Optional<InvoiceKey> after,
      int limit,
      Optional<LocalDate> due) {
    List<BalanceRow> all =
        invoices.values().stream()
            .filter(i -> due.map(d -> d.equals(i.due)).orElse(true))
            .filter(i -> !i.issuedAt.isAfter(reference.asOf()))
            .filter(i -> i.issuedRevision <= reference.ledgerRevision())
            .filter(i -> filter.studentIds().map(s -> s.contains(i.student)).orElse(true))
            .filter(i -> filter.billingMonthFrom().map(m -> !i.month.isBefore(m)).orElse(true))
            .filter(i -> filter.billingMonthTo().map(m -> !i.month.isAfter(m)).orElse(true))
            .map(i -> row(i, reference))
            .filter(r -> matches(r, filter.status()))
            .sorted(Comparator.comparing(BalanceRow::key))
            .toList();
    BalanceTotals totals = totals(all);
    Set<SourceProblem> reasons = EnumSet.noneOf(SourceProblem.class);
    all.forEach(r -> reasons.addAll(r.completenessReasons()));
    List<BalanceRow> page =
        all.stream()
            .filter(r -> after.map(k -> r.key().compareTo(k) > 0).orElse(true))
            .limit(limit + 1L)
            .toList();
    boolean more = page.size() > limit;
    List<BalanceRow> rows = more ? page.subList(0, limit) : page;
    return new BalancePage(
        rows,
        totals,
        reasons.isEmpty(),
        reasons,
        reference,
        more ? Optional.of(rows.get(rows.size() - 1).key()) : Optional.empty());
  }

  private static boolean matches(BalanceRow row, BalanceFilter.Status status) {
    if (!row.complete()) {
      return true;
    }
    return switch (status) {
      case ALL -> true;
      case OUTSTANDING -> row.positiveOutstanding().signum() > 0;
      case CREDIT -> row.credit().signum() > 0;
      case SETTLED -> row.positiveOutstanding().signum() == 0 && row.credit().signum() == 0;
    };
  }

  /** {adjustments, outstanding, credit, receipts} at the reference. */
  private static BigInteger[] amounts(Invoice i, BalanceReference reference) {
    BigInteger adjustments = BigInteger.ZERO;
    BigInteger receipts = BigInteger.ZERO;
    for (Event e : i.events) {
      if (e.postedAt.isAfter(reference.asOf()) || e.revision > reference.ledgerRevision()) {
        continue;
      }
      switch (e.kind) {
        case ADJUSTMENT -> adjustments = adjustments.add(e.amount);
        case RECEIPT -> receipts = receipts.add(e.amount);
        case REVERSAL -> receipts = receipts.subtract(e.amount);
      }
    }
    BigInteger balance = i.original.add(adjustments).subtract(receipts);
    return new BigInteger[] {
      adjustments, balance.max(BigInteger.ZERO), balance.negate().max(BigInteger.ZERO), receipts
    };
  }

  private static BalanceRow row(Invoice i, BalanceReference reference) {
    BigInteger[] a = amounts(i, reference);
    boolean complete = i.problems.isEmpty();
    return new BalanceRow(
        i.id,
        i.reference,
        i.student,
        i.month,
        i.due,
        i.original,
        complete ? a[0] : null,
        complete ? i.original.add(a[0]) : null,
        complete ? a[3] : null,
        complete ? a[1] : null,
        complete ? a[2] : null,
        complete,
        i.problems,
        new KnownPostedAmounts(i.original, a[0], a[3]),
        reference);
  }

  private BalanceTotals totals(List<BalanceRow> rows) {
    BigInteger original = sum(rows, BalanceRow::originalTotal);
    BigInteger knownOutstanding =
        rows.stream()
            .filter(BalanceRow::complete)
            .map(BalanceRow::positiveOutstanding)
            .reduce(BigInteger.ZERO, BigInteger::add);
    BigInteger knownCredit =
        rows.stream()
            .filter(BalanceRow::complete)
            .map(BalanceRow::credit)
            .reduce(BigInteger.ZERO, BigInteger::add);
    KnownBalanceTotals known = new KnownBalanceTotals(original, knownOutstanding, knownCredit);
    if (rows.stream().anyMatch(r -> !r.complete())) {
      return new BalanceTotals(rows.size(), null, null, null, null, null, null, known, false);
    }
    BigInteger skew = skewTotals ? BigInteger.ONE : BigInteger.ZERO;
    return new BalanceTotals(
        rows.size(),
        original.add(skew),
        sum(rows, BalanceRow::netAdjustments),
        sum(rows, BalanceRow::adjustedCharges).add(skew),
        sum(rows, BalanceRow::netReceipts),
        knownOutstanding.add(skew),
        knownCredit,
        known,
        true);
  }

  private static BigInteger sum(
      List<BalanceRow> rows, java.util.function.Function<BalanceRow, BigInteger> amount) {
    return rows.stream().map(amount).reduce(BigInteger.ZERO, BigInteger::add);
  }
}
