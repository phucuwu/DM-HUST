package vn.edu.hust.dmhust.modules.notification.api.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import vn.edu.hust.dmhust.modules.notification.application.debtreport.DebtReportCoverage;

/** Whether 2.06 confirmed the whole filtered set, and what was read. */
@Schema(name = "DebtReportCoverage")
public record DebtReportCoverageResponse(
    boolean complete,
    @Schema(description = "The source problems 2.06 named when the set is incomplete.")
        List<String> reasons,
    @Schema(description = "The 2.06 ledger revision the report was read at.") long sourceRevision,
    @Schema(description = "Number of invoices in the whole filtered report.") long invoiceCount) {

  public DebtReportCoverageResponse {
    reasons = List.copyOf(reasons);
  }

  public static DebtReportCoverageResponse from(DebtReportCoverage coverage) {
    return new DebtReportCoverageResponse(
        coverage.complete(),
        coverage.reasons(),
        coverage.sourceRevision(),
        coverage.invoiceCount());
  }
}
