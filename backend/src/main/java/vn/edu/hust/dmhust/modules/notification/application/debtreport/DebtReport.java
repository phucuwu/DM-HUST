package vn.edu.hust.dmhust.modules.notification.application.debtreport;

import java.time.Instant;
import java.util.List;
import vn.edu.hust.dmhust.modules.notification.domain.DebtReportLine;

/**
 * The debt report at one reference (US-S2-F17-006): every matching row in report order, the
 * students' totals, the totals, the flags and the fingerprint the CSV request repeats.
 */
public record DebtReport(
    Instant reference,
    DebtReportCoverage coverage,
    DebtReportFilters filters,
    List<DebtReportLine> rows,
    List<StudentDebtTotal> studentTotals,
    DebtReportTotals totals,
    List<DebtReportFlag> flags,
    String resultFingerprint) {

  public DebtReport {
    rows = List.copyOf(rows);
    studentTotals = List.copyOf(studentTotals);
    flags = List.copyOf(flags);
  }

  /** Whether a result is flagged, so totals and CSV are withheld. */
  public boolean flagged() {
    return !flags.isEmpty();
  }
}
