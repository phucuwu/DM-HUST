package vn.edu.hust.dmhust.modules.notification.application.debtreport;

import java.math.BigInteger;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.modules.finance.contract.BalanceFilter;
import vn.edu.hust.dmhust.modules.finance.contract.BalancePage;
import vn.edu.hust.dmhust.modules.finance.contract.BalanceReference;
import vn.edu.hust.dmhust.modules.finance.contract.BalanceRow;
import vn.edu.hust.dmhust.modules.finance.contract.BalanceSlice;
import vn.edu.hust.dmhust.modules.finance.contract.BalanceTotals;
import vn.edu.hust.dmhust.modules.finance.contract.Coverage.SourceProblem;
import vn.edu.hust.dmhust.modules.finance.contract.InvoiceKey;
import vn.edu.hust.dmhust.modules.finance.contract.PostedBalanceQuery;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.modules.identity.contract.Permissions;
import vn.edu.hust.dmhust.modules.notification.domain.DebtReportFingerprint;
import vn.edu.hust.dmhust.modules.notification.domain.DebtReportLine;
import vn.edu.hust.dmhust.modules.notification.domain.DebtReportStatus;
import vn.edu.hust.dmhust.modules.student.contract.StudentLabels;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ValidationError;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

/**
 * The Finance debt report at a reference (US-S2-F17-006), computed on each request from 2.06's
 * posted balances ({@code finance.contract.PostedBalanceQuery} v1, research R-06). 2.08 stores no
 * balance and changes nothing.
 */
@Service
@Transactional(readOnly = true)
public class ReadDebtReportHandler {

  /**
   * Rows read per call of {@link PostedBalanceQuery}: the bound of C's report read, which also
   * matches the plan's report size (about 15,000 rows). Pages are joined at one reference, so the
   * report does not depend on it.
   */
  static final int SOURCE_BATCH = 15_000;

  /**
   * Rows per call of {@link PostedBalanceQuery#reportRowsAfter}. A page is in memory twice while it
   * is read, next to the lines of all pages before it, so these later pages are smaller.
   */
  static final int ROWS_BATCH = 5_000;

  private static final String INVOICE = "INVOICE";
  private static final String REPORT = "REPORT";
  private static final String INCOMPLETE = "INCOMPLETE";
  private static final String UNRECONCILED = "UNRECONCILED";

  private final PostedBalanceQuery balances;
  private final Permissions permissions;
  private final Clock clock;
  private final BusinessCalendar calendar;
  private final StudentLabels labels;

  public ReadDebtReportHandler(
      PostedBalanceQuery balances,
      Permissions permissions,
      Clock clock,
      BusinessCalendar calendar,
      StudentLabels labels) {
    this.balances = balances;
    this.permissions = permissions;
    this.clock = clock;
    this.calendar = calendar;
    this.labels = labels;
  }

  /**
   * The report for {@code query}; its reference defaults to now.
   *
   * @throws DomainException 400 for a reference in the future
   */
  // TRACE: US-S2-F17-006 AC-S2-F17-006-01 AC-S2-F17-006-02 AC-S2-F17-006-03 AC-S2-F17-006-04
  // TRACE: US-S2-F17-006 AC-S2-F17-006-05 AC-S2-F17-006-06
  public DebtReport report(DebtReportQuery query) {
    permissions.require(Operation.FINANCE_DEBT_REPORT_READ);
    Set<DebtReportStatus> requested = query.statuses();
    Instant now = clock.instant();
    Instant asOf = query.reference() == null ? now : query.reference();
    if (asOf.isAfter(now)) {
      throw DomainException.validation(
          List.of(new ValidationError("reference", "INVALID", "Is in the future.")));
    }
    BalanceReference reference = balances.captureReadReference(asOf);
    List<DebtReportStatus> statuses = requested.stream().sorted(Comparator.naturalOrder()).toList();
    DebtReportFilters filters =
        new DebtReportFilters(query.studentAccountId(), query.billingMonth(), statuses);

    Reading reading = new Reading();
    for (BalanceFilter.Status status : sourceStatuses(statuses)) {
      readAll(reference, filter(query, status), reading);
    }
    List<DebtReportLine> lines = reading.lines();
    boolean sourceComplete = reading.complete;
    boolean reconciled = reading.reconciled;

    List<DebtReportFlag> flags = new ArrayList<>();
    if (!sourceComplete) {
      flags.add(new DebtReportFlag(REPORT, null, INCOMPLETE, names(reading.sourceProblems)));
    }
    if (!reconciled) {
      flags.add(new DebtReportFlag(REPORT, null, UNRECONCILED, List.of()));
    }
    for (DebtReportLine line : lines) {
      if (!line.complete()) {
        flags.add(
            new DebtReportFlag(
                INVOICE,
                line.invoiceRef(),
                INCOMPLETE,
                names(reading.rowProblems.get(line.invoiceId()))));
      }
    }
    boolean reportFlagged = !sourceComplete || !reconciled;
    LocalDate businessDate = calendar.dateOf(reference.asOf());
    DebtReportTotals totals =
        flags.isEmpty() ? totals(lines, businessDate) : DebtReportTotals.withheld();

    // A corrected Student ID or name changes what the CSV shows, so it changes the result too.
    Map<UUID, DebtReportStudent> students = students(lines);
    String fingerprint =
        DebtReportFingerprint.of(
            reference.asOf(),
            filters.canonical(),
            reference.contractVersion(),
            lines,
            lines.stream()
                .map(DebtReportLine::studentAccountId)
                .distinct()
                .filter(students::containsKey)
                .map(id -> students.get(id).canonical(id))
                .toList(),
            flags.stream().map(DebtReportFlag::canonical).toList());
    return new DebtReport(
        reference.asOf(),
        new DebtReportCoverage(
            sourceComplete,
            names(reading.sourceProblems),
            reference.ledgerRevision(),
            lines.size()),
        filters,
        lines,
        studentTotals(lines, reportFlagged),
        totals,
        flags,
        fingerprint,
        students);
  }

  /** At most this many ids per call of {@link StudentLabels#of}. */
  private static final int LABEL_BATCH = 1000;

  /**
   * The known labels of the rows' students (AC-S2-F17-006-01), read in batches the label contract
   * accepts. A student without a known label has no entry.
   */
  // TRACE: US-S2-F17-006 AC-S2-F17-006-01
  private Map<UUID, DebtReportStudent> students(List<DebtReportLine> lines) {
    List<UUID> ids = lines.stream().map(DebtReportLine::studentAccountId).distinct().toList();
    Map<UUID, DebtReportStudent> students = new LinkedHashMap<>();
    for (int from = 0; from < ids.size(); from += LABEL_BATCH) {
      labels
          .of(ids.subList(from, Math.min(from + LABEL_BATCH, ids.size())))
          .forEach((id, label) -> {
            if (label instanceof StudentLabels.Label.Known known) {
              students.put(id, new DebtReportStudent(known.studentId(), known.fullName()));
            }
          });
    }
    return students;
  }

  /** One 2.06 status filter per requested status; {@code ALL} covers the three others. */
  private static List<BalanceFilter.Status> sourceStatuses(List<DebtReportStatus> statuses) {
    Set<DebtReportStatus> wanted = EnumSet.copyOf(statuses);
    if (wanted.contains(DebtReportStatus.ALL)
        || wanted.containsAll(
            EnumSet.of(
                DebtReportStatus.OUTSTANDING, DebtReportStatus.SETTLED, DebtReportStatus.CREDIT))) {
      return List.of(BalanceFilter.Status.ALL);
    }
    return wanted.stream().map(s -> BalanceFilter.Status.valueOf(s.name())).toList();
  }

  private static BalanceFilter filter(DebtReportQuery query, BalanceFilter.Status status) {
    Optional<LocalDate> month = Optional.ofNullable(query.billingMonth()).map(m -> m.atDay(1));
    return new BalanceFilter(
        Optional.ofNullable(query.studentAccountId()).map(Set::of), month, month, status);
  }

  /**
   * Every page of one filter at one reference. The first page carries the totals of the whole
   * filter. When it is complete, the later pages read rows only, and {@link Part#reconciles} checks
   * those rows against the totals. No page is kept in a variable, so that its rows can be freed
   * while the next page is read.
   */
  private void readAll(BalanceReference reference, BalanceFilter filter, Reading reading) {
    Part part = new Part(reading);
    Optional<InvoiceKey> after =
        part.add(balances.readReportAt(reference, filter, Optional.empty(), SOURCE_BATCH));
    boolean rowsOnly = part.complete;
    while (after.isPresent()) {
      after =
          rowsOnly
              ? part.add(balances.reportRowsAfter(reference, filter, after.get(), ROWS_BATCH))
              : part.add(balances.readReportAt(reference, filter, after, SOURCE_BATCH));
    }
    if (!part.complete) {
      reading.complete = false;
    } else if (!part.reconciles()) {
      reading.reconciled = false;
    }
  }

  private static DebtReportTotals totals(List<DebtReportLine> lines, LocalDate businessDate) {
    BigInteger outstanding = BigInteger.ZERO;
    BigInteger overdue = BigInteger.ZERO;
    BigInteger credit = BigInteger.ZERO;
    for (DebtReportLine line : lines) {
      outstanding = outstanding.add(line.outstanding());
      credit = credit.add(line.credit());
      if (line.overdueOn(businessDate)) {
        overdue = overdue.add(line.outstanding());
      }
    }
    return new DebtReportTotals(outstanding, overdue, credit);
  }

  private static List<StudentDebtTotal> studentTotals(
      List<DebtReportLine> lines, boolean reportFlagged) {
    Map<UUID, List<DebtReportLine>> byStudent = new LinkedHashMap<>();
    for (DebtReportLine line : lines) {
      byStudent.computeIfAbsent(line.studentAccountId(), k -> new ArrayList<>()).add(line);
    }
    List<StudentDebtTotal> result = new ArrayList<>(byStudent.size());
    byStudent.forEach((student, own) -> {
      if (reportFlagged || own.stream().anyMatch(l -> !l.complete())) {
        result.add(new StudentDebtTotal(student, null, null));
      } else {
        result.add(
            new StudentDebtTotal(
                student,
                own.stream()
                    .map(DebtReportLine::outstanding)
                    .reduce(BigInteger.ZERO, BigInteger::add),
                own.stream().map(DebtReportLine::credit).reduce(BigInteger.ZERO, BigInteger::add)));
      }
    });
    return result;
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

  /** What the pages of every requested status leave behind: the lines, but not the source rows. */
  private static final class Reading {
    /** By invoice, because an incomplete invoice is in the result of every status. */
    private final Map<UUID, DebtReportLine> lines = new LinkedHashMap<>();

    private final Map<UUID, Set<SourceProblem>> rowProblems = new HashMap<>();
    private final Set<SourceProblem> sourceProblems = EnumSet.noneOf(SourceProblem.class);
    private boolean complete = true;
    private boolean reconciled = true;

    /** The lines in report order, which is 2.06's order. */
    private List<DebtReportLine> lines() {
      return lines.values().stream()
          .sorted(
              Comparator.comparing(line ->
                  new InvoiceKey(
                      line.billingMonth().atDay(1), line.studentAccountId(), line.invoiceId())))
          .toList();
    }
  }

  /** The pages of one status: turns their rows into lines and adds up the amounts to reconcile. */
  private static final class Part {
    private final Reading reading;
    private boolean complete = true;
    private BalanceTotals totals;
    private boolean rowsComplete = true;
    private long count;
    private BigInteger originalTotal = BigInteger.ZERO;
    private BigInteger netAdjustments = BigInteger.ZERO;
    private BigInteger adjustedCharges = BigInteger.ZERO;
    private BigInteger netReceipts = BigInteger.ZERO;
    private BigInteger outstanding = BigInteger.ZERO;
    private BigInteger credit = BigInteger.ZERO;

    private Part(Reading reading) {
      this.reading = reading;
    }

    private Optional<InvoiceKey> add(BalancePage page) {
      if (totals == null) {
        totals = page.totals();
      }
      complete = complete && page.complete();
      reading.sourceProblems.addAll(page.completenessReasons());
      page.rows().forEach(this::add);
      return page.nextKey();
    }

    private Optional<InvoiceKey> add(BalanceSlice slice) {
      for (BalanceRow row : slice.rows()) {
        complete = complete && row.complete();
        reading.sourceProblems.addAll(row.completenessReasons());
        add(row);
      }
      return slice.nextKey();
    }

    private void add(BalanceRow row) {
      reading.lines.putIfAbsent(row.invoiceId(), line(row));
      count++;
      if (!row.complete()) {
        rowsComplete = false;
        reading.rowProblems.putIfAbsent(row.invoiceId(), row.completenessReasons());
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
