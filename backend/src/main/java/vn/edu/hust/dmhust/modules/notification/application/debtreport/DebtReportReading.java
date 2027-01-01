package vn.edu.hust.dmhust.modules.notification.application.debtreport;

import java.math.BigInteger;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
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
import vn.edu.hust.dmhust.modules.finance.contract.BalanceTotals;
import vn.edu.hust.dmhust.modules.finance.contract.Coverage.SourceProblem;
import vn.edu.hust.dmhust.modules.finance.contract.InvoiceKey;
import vn.edu.hust.dmhust.modules.finance.contract.PostedBalanceQuery;
import vn.edu.hust.dmhust.modules.notification.domain.DebtReportLine;

/**
 * Reads the rows of one debt report from 2.06 at one reference (US-S2-F17-006), page by page, and
 * checks them against 2.06's totals. It keeps the report's lines, but not the source rows: a long
 * report would otherwise be in memory twice.
 */
final class DebtReportReading {

  /**
   * Rows read per call of {@link PostedBalanceQuery}: the bound of C's report read, which also
   * matches the plan's report size (about 15,000 rows). Pages are joined at one reference, so the
   * report does not depend on it.
   */
  static final int SOURCE_BATCH = 15_000;

  /** After this many months without a row, the rest of the filter is read as one range. */
  static final int EMPTY_MONTHS = 12;

  private final PostedBalanceQuery balances;
  private final BalanceReference reference;

  /** By invoice, because an incomplete invoice is in the result of every status. */
  private final Map<UUID, DebtReportLine> lines = new LinkedHashMap<>();

  private final Map<UUID, Set<SourceProblem>> rowProblems = new HashMap<>();
  private final Set<SourceProblem> sourceProblems = EnumSet.noneOf(SourceProblem.class);
  private boolean complete = true;
  private boolean reconciled = true;

  DebtReportReading(PostedBalanceQuery balances, BalanceReference reference) {
    this.balances = balances;
    this.reference = reference;
  }

  /** The lines of every filter read so far, each once, in report order, which is 2.06's order. */
  List<DebtReportLine> lines() {
    return lines.values().stream()
        .sorted(
            Comparator.comparing(line ->
                new InvoiceKey(
                    line.billingMonth().atDay(1), line.studentAccountId(), line.invoiceId())))
        .toList();
  }

  /** Whether 2.06 had complete facts for every filter. */
  boolean complete() {
    return complete;
  }

  /** Whether the rows of every complete filter sum to 2.06's totals. */
  boolean reconciled() {
    return reconciled;
  }

  /** Why the facts are incomplete. */
  List<String> problems() {
    return names(sourceProblems);
  }

  /** Why the balance of an incomplete line is missing. */
  List<String> problems(DebtReportLine line) {
    return names(rowProblems.get(line.invoiceId()));
  }

  /**
   * Adds every row of one filter. The first page carries the totals of the whole filter, and {@link
   * Part#reconciles} checks all rows against them.
   */
  // TRACE: US-S2-F17-006 AC-S2-F17-006-05 AC-S2-F17-006-06
  void read(BalanceFilter filter) {
    Part part = new Part();
    Optional<InvoiceKey> after = readPage(filter, Optional.empty(), part);
    if (after.isPresent()) {
      if (filter.billingMonthFrom().isPresent()) {
        readRest(filter, after, part);
      } else {
        readMonths(filter, after.get(), part);
      }
    }
    if (!part.pagesComplete) {
      complete = false;
    } else if (!part.reconciles()) {
      reconciled = false;
    }
  }

  /**
   * The rows after the first page, one billing month at a time. 2.06 calculates every balance of
   * the filter again for each page, so a filter of one month keeps that to one month. Rows come in
   * order of month. The last read has no end month, so no row is left out; the number of rows in
   * the totals only says when to make it.
   */
  private void readMonths(BalanceFilter filter, InvoiceKey after, Part part) {
    LocalDate month = after.billingMonth();
    readRest(months(filter, month, Optional.of(month)), Optional.of(after), part);
    int empty = 0;
    while (part.count < part.totals.invoiceCount() && empty < EMPTY_MONTHS) {
      month = month.plusMonths(1);
      long before = part.count;
      readRest(months(filter, month, Optional.of(month)), Optional.empty(), part);
      empty = part.count == before ? empty + 1 : 0;
    }
    readRest(months(filter, month.plusMonths(1), Optional.empty()), Optional.empty(), part);
  }

  private void readRest(BalanceFilter filter, Optional<InvoiceKey> after, Part part) {
    Optional<InvoiceKey> next = readPage(filter, after, part);
    while (next.isPresent()) {
      next = readPage(filter, next, part);
    }
  }

  /** The page is not kept in a variable, so that its rows can be freed while the next is read. */
  private Optional<InvoiceKey> readPage(
      BalanceFilter filter, Optional<InvoiceKey> after, Part part) {
    return part.add(balances.readReportAt(reference, filter, after, SOURCE_BATCH));
  }

  private static BalanceFilter months(
      BalanceFilter filter, LocalDate from, Optional<LocalDate> to) {
    return new BalanceFilter(filter.studentIds(), Optional.of(from), to, filter.status());
  }

  /** Equal amounts of a row share one object: an unpaid invoice has its original charges thrice. */
  private static DebtReportLine line(BalanceRow row) {
    BigInteger original = row.originalTotal();
    BigInteger adjusted = same(original, row.adjustedCharges());
    return new DebtReportLine(
        row.invoiceId(),
        row.invoiceReference(),
        row.studentAccountId(),
        YearMonth.from(row.billingMonth()),
        row.dueDate(),
        original,
        row.netAdjustments(),
        adjusted,
        same(adjusted, row.netReceipts()),
        same(adjusted, row.positiveOutstanding()),
        row.credit());
  }

  private static BigInteger same(BigInteger known, BigInteger amount) {
    return amount != null && amount.equals(known) ? known : amount;
  }

  private static List<String> names(Set<SourceProblem> problems) {
    return problems.stream().map(Enum::name).sorted().toList();
  }

  /** The pages of one status: turns their rows into lines and adds up the amounts to reconcile. */
  private final class Part {
    private boolean pagesComplete = true;
    private BalanceTotals totals;
    private boolean rowsComplete = true;
    private long count;
    private BigInteger originalTotal = BigInteger.ZERO;
    private BigInteger netAdjustments = BigInteger.ZERO;
    private BigInteger adjustedCharges = BigInteger.ZERO;
    private BigInteger netReceipts = BigInteger.ZERO;
    private BigInteger outstanding = BigInteger.ZERO;
    private BigInteger credit = BigInteger.ZERO;

    private Optional<InvoiceKey> add(BalancePage page) {
      if (totals == null) {
        totals = page.totals();
      }
      pagesComplete = pagesComplete && page.complete();
      sourceProblems.addAll(page.completenessReasons());
      page.rows().forEach(this::add);
      return page.nextKey();
    }

    private void add(BalanceRow row) {
      lines.putIfAbsent(row.invoiceId(), line(row));
      count++;
      if (!row.complete()) {
        rowsComplete = false;
        rowProblems.putIfAbsent(row.invoiceId(), row.completenessReasons());
        return;
      }
      originalTotal = originalTotal.add(row.originalTotal());
      netAdjustments = netAdjustments.add(row.netAdjustments());
      adjustedCharges = adjustedCharges.add(row.adjustedCharges());
      netReceipts = netReceipts.add(row.netReceipts());
      outstanding = outstanding.add(row.positiveOutstanding());
      credit = credit.add(row.credit());
    }

    /** Whether the rows sum to 2.06's totals for the same filter and reference (006-05). */
    private boolean reconciles() {
      return rowsComplete
          && totals.invoiceCount() == count
          && originalTotal.equals(totals.originalTotal())
          && netAdjustments.equals(totals.netAdjustments())
          && adjustedCharges.equals(totals.adjustedCharges())
          && netReceipts.equals(totals.netReceipts())
          && outstanding.equals(totals.positiveOutstanding())
          && credit.equals(totals.credit());
    }
  }
}
