package vn.edu.hust.dmhust.modules.notification.application.debtreport;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.notification.domain.DebtReportLine;

/**
 * The debt report at one reference (US-S2-F17-006): every matching row in report order, the
 * students' totals, the totals, the flags and the fingerprint the CSV request repeats, with the
 * Student ID and name of each row's student whose label is known (AC-S2-F17-006-01).
 */
public record DebtReport(
    Instant reference,
    DebtReportCoverage coverage,
    DebtReportFilters filters,
    List<DebtReportLine> rows,
    List<StudentDebtTotal> studentTotals,
    DebtReportTotals totals,
    List<DebtReportFlag> flags,
    String resultFingerprint,
    Map<UUID, DebtReportStudent> students) {

  public DebtReport {
    rows = List.copyOf(rows);
    students = Map.copyOf(students);
    studentTotals = List.copyOf(studentTotals);
    flags = List.copyOf(flags);
  }

  /** The Student ID and name of {@code studentAccountId}; empty when its label is not known. */
  public java.util.Optional<DebtReportStudent> student(UUID studentAccountId) {
    return java.util.Optional.ofNullable(students.get(studentAccountId));
  }

  /** Whether a result is flagged, so totals and CSV are withheld. */
  public boolean flagged() {
    return !flags.isEmpty();
  }
}
