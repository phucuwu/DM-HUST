package vn.edu.hust.dmhust.modules.notification.api.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import vn.edu.hust.dmhust.modules.notification.application.debtreport.DebtReport;
import vn.edu.hust.dmhust.modules.notification.domain.DebtReportLine;

/**
 * The debt report at a reference (contracts/http-api.md §2): one page of rows, the totals of the
 * students on that page and of the whole report, the flags and the fingerprint to export with.
 */
@Schema(name = "DebtReport")
public record DebtReportResponse(
    Instant reference,
    DebtReportCoverageResponse coverage,
    DebtReportFiltersResponse filters,
    List<DebtReportRowResponse> rows,
    int page,
    int size,
    long totalElements,
    int totalPages,
    @Schema(description = "Totals over the whole report of the students on this page.")
        List<StudentDebtTotalResponse> studentTotals,
    DebtReportTotalsResponse totals,
    List<DebtReportFlagResponse> flags,
    @Schema(description = "Repeat it to export this result as CSV.") String resultFingerprint) {

  public DebtReportResponse {
    rows = List.copyOf(rows);
    studentTotals = List.copyOf(studentTotals);
    flags = List.copyOf(flags);
  }

  public static DebtReportResponse from(DebtReport report, int page, int size) {
    long total = report.rows().size();
    int from = (int) Math.min((long) page * size, total);
    int to = (int) Math.min((long) from + size, total);
    List<DebtReportLine> slice = report.rows().subList(from, to);
    Set<UUID> students =
        slice.stream().map(DebtReportLine::studentAccountId).collect(Collectors.toSet());
    return new DebtReportResponse(
        report.reference(),
        DebtReportCoverageResponse.from(report.coverage()),
        DebtReportFiltersResponse.from(report.filters()),
        slice.stream().map(line -> DebtReportRowResponse.from(line, report)).toList(),
        page,
        size,
        total,
        (int) ((total + size - 1) / size),
        report.studentTotals().stream()
            .filter(t -> students.contains(t.studentAccountId()))
            .map(StudentDebtTotalResponse::from)
            .toList(),
        DebtReportTotalsResponse.from(report.totals()),
        report.flags().stream().map(DebtReportFlagResponse::from).toList(),
        report.resultFingerprint());
  }
}
