package vn.edu.hust.dmhust.modules.notification.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.notification.api.response.DebtReportResponse;
import vn.edu.hust.dmhust.modules.notification.application.debtreport.DebtReportExport;
import vn.edu.hust.dmhust.modules.notification.application.debtreport.DebtReportQuery;
import vn.edu.hust.dmhust.modules.notification.application.debtreport.ManageDebtReportExportHandler;
import vn.edu.hust.dmhust.modules.notification.application.debtreport.ReadDebtReportHandler;
import vn.edu.hust.dmhust.platform.web.ApiResponse;
import vn.edu.hust.dmhust.platform.web.PageQuery;

/**
 * The Finance debt report and its CSV export (S2-F17 contract http-api §2).
 *
 * <p>Off unless {@code dms.notification.debt-report.enabled=true}: the report reads C's posted
 * balances, so without their tables the endpoints do not exist rather than failing. {@code
 * application.yml} turns it on now that C's {@code finance/} changesets are in the master changelog
 * (record 22 C-3).
 */
@RestController
@ConditionalOnProperty(name = "dms.notification.debt-report.enabled", havingValue = "true")
@Tag(name = "debt-report-controller")
public class DebtReportController {

  private static final MediaType CSV = new MediaType("text", "csv", StandardCharsets.UTF_8);

  private final ReadDebtReportHandler read;
  private final ManageDebtReportExportHandler export;

  public DebtReportController(ReadDebtReportHandler read, ManageDebtReportExportHandler export) {
    this.read = read;
    this.export = export;
  }

  /** The report at {@code reference}, default now; without a status, outstanding invoices only. */
  @Operation(operationId = "getDebtReport", summary = "Debt report at a reference")
  @GetMapping("/api/finance/debt-report")
  // TRACE: US-S2-F17-006 AC-S2-F17-006-01 AC-S2-F17-006-04
  public ApiResponse<DebtReportResponse> report(
      @RequestParam(required = false) Instant reference,
      @RequestParam(required = false) UUID studentId,
      @RequestParam(required = false) YearMonth billingMonth,
      @RequestParam(required = false) List<String> status,
      PageQuery page) {
    DebtReportQuery query = new DebtReportQuery(reference, studentId, billingMonth, status);
    return ApiResponse.ok(DebtReportResponse.from(read.report(query), page.page(), page.size()));
  }

  /**
   * The same rows as CSV, for the reference, filters and fingerprint of a viewed report. 409 {@code
   * REPORT_CHANGED} when the result changed since; 409 {@code REPORT_INCOMPLETE} when flagged.
   */
  @Operation(operationId = "exportDebtReportCsv", summary = "Export a viewed debt report as CSV")
  @GetMapping("/api/finance/debt-report.csv")
  // TRACE: US-S2-F17-007 AC-S2-F17-007-01 AC-S2-F17-007-02
  public ResponseEntity<byte[]> csv(
      @RequestParam(required = false) Instant reference,
      @RequestParam(required = false) UUID studentId,
      @RequestParam(required = false) YearMonth billingMonth,
      @RequestParam(required = false) List<String> status,
      @RequestParam(required = false) String fingerprint) {
    DebtReportQuery query = new DebtReportQuery(reference, studentId, billingMonth, status);
    DebtReportExport file = export.export(query, fingerprint);
    return ResponseEntity.ok()
        .contentType(CSV)
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition.attachment().filename(file.fileName()).build().toString())
        .body(file.csv().getBytes(StandardCharsets.UTF_8));
  }
}
