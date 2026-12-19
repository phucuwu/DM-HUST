package vn.edu.hust.dmhust.modules.notification.api.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigInteger;
import vn.edu.hust.dmhust.modules.notification.application.debtreport.DebtReportTotals;

/**
 * Totals over the whole filtered report, in whole VND; all null when a result is flagged (no final
 * reconciled total).
 */
@Schema(name = "DebtReportTotals")
public record DebtReportTotalsResponse(
    @Schema(description = "Sum of positive outstanding amounts.") BigInteger outstanding,
    @Schema(description = "The part of it past its due date at the reference.") BigInteger overdue,
    @Schema(description = "Sum of credits, kept apart from outstanding.") BigInteger credit) {

  public static DebtReportTotalsResponse from(DebtReportTotals totals) {
    return new DebtReportTotalsResponse(totals.outstanding(), totals.overdue(), totals.credit());
  }
}
