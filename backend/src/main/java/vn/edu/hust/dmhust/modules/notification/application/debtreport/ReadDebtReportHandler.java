package vn.edu.hust.dmhust.modules.notification.application.debtreport;

import java.math.BigInteger;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Function;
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

    Map<UUID, BalanceRow> merged = new LinkedHashMap<>();
    Set<String> sourceProblems = new TreeSet<>();
    boolean sourceComplete = true;
    boolean reconciled = true;
    for (BalanceFilter.Status status : sourceStatuses(statuses)) {
      Part part = readAll(reference, filter(query, status));
      part.rows.forEach(row -> merged.putIfAbsent(row.invoiceId(), row));
      if (!part.complete) {
        sourceComplete = false;
        part.problems.forEach(p -> sourceProblems.add(p.name()));
      } else if (!reconciles(part.rows, part.totals)) {
        reconciled = false;
      }
    }
    List<BalanceRow> ordered =
        merged.values().stream().sorted(Comparator.comparing(BalanceRow::key)).toList();
    List<DebtReportLine> lines = ordered.stream().map(ReadDebtReportHandler::line).toList();

    List<DebtReportFlag> flags = new ArrayList<>();
    if (!sourceComplete) {
      flags.add(new DebtReportFlag(REPORT, null, INCOMPLETE, List.copyOf(sourceProblems)));
    }
    if (!reconciled) {
      flags.add(new DebtReportFlag(REPORT, null, UNRECONCILED, List.of()));
    }
    for (BalanceRow row : ordered) {
      if (!row.complete()) {
        flags.add(
            new DebtReportFlag(
                INVOICE, row.invoiceReference(), INCOMPLETE, names(row.completenessReasons())));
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
            sourceComplete, List.copyOf(sourceProblems), reference.ledgerRevision(), lines.size()),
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
   * filter. When it is complete, the later pages read rows only, and {@link #reconciles} checks
   * those rows against the totals.
   */
  private Part readAll(BalanceReference reference, BalanceFilter filter) {
    BalancePage first = balances.readReportAt(reference, filter, Optional.empty(), SOURCE_BATCH);
    List<BalanceRow> rows = new ArrayList<>(first.rows());
    Set<SourceProblem> problems = EnumSet.noneOf(SourceProblem.class);
    problems.addAll(first.completenessReasons());
    Optional<InvoiceKey> after = first.nextKey();
    while (after.isPresent()) {
      if (first.complete()) {
        BalanceSlice slice = balances.reportRowsAfter(reference, filter, after.get(), SOURCE_BATCH);
        rows.addAll(slice.rows());
        slice.rows().forEach(row -> problems.addAll(row.completenessReasons()));
        after = slice.nextKey();
      } else {
        BalancePage page = balances.readReportAt(reference, filter, after, SOURCE_BATCH);
        rows.addAll(page.rows());
        problems.addAll(page.completenessReasons());
        after = page.nextKey();
      }
    }
    return new Part(rows, first.totals(), problems.isEmpty(), problems);
  }

  /** Whether the rows sum to 2.06's totals for the same filter and reference (AC-S2-F17-006-05). */
  private static boolean reconciles(List<BalanceRow> rows, BalanceTotals totals) {
    if (totals.invoiceCount() != rows.size() || rows.stream().anyMatch(r -> !r.complete())) {
      return false;
    }
    return sum(rows, BalanceRow::originalTotal).equals(totals.originalTotal())
        && sum(rows, BalanceRow::netAdjustments).equals(totals.netAdjustments())
        && sum(rows, BalanceRow::adjustedCharges).equals(totals.adjustedCharges())
        && sum(rows, BalanceRow::netReceipts).equals(totals.netReceipts())
        && sum(rows, BalanceRow::positiveOutstanding).equals(totals.positiveOutstanding())
        && sum(rows, BalanceRow::credit).equals(totals.credit());
  }

  private static BigInteger sum(List<BalanceRow> rows, Function<BalanceRow, BigInteger> amount) {
    return rows.stream().map(amount).reduce(BigInteger.ZERO, BigInteger::add);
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

  private static DebtReportLine line(BalanceRow row) {
    return new DebtReportLine(
        row.invoiceId(),
        row.invoiceReference(),
        row.studentAccountId(),
        YearMonth.from(row.billingMonth()),
        row.dueDate(),
        row.originalTotal(),
        row.netAdjustments(),
        row.adjustedCharges(),
        row.netReceipts(),
        row.positiveOutstanding(),
        row.credit());
  }

  private static List<String> names(Set<SourceProblem> problems) {
    return problems.stream().map(Enum::name).sorted().toList();
  }

  private record Part(
      List<BalanceRow> rows, BalanceTotals totals, boolean complete, Set<SourceProblem> problems) {}
}
