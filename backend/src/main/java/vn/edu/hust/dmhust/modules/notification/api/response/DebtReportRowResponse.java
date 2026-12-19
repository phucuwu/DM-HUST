package vn.edu.hust.dmhust.modules.notification.api.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigInteger;
import java.time.LocalDate;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.notification.domain.DebtReportLine;

/**
 * One issued invoice at the report reference, in whole VND. The derived amounts are null for an
 * invoice whose balance is flagged.
 */
@Schema(name = "DebtReportRow")
public record DebtReportRowResponse(
    String invoiceRef,
    UUID studentAccountId,
    @Schema(description = "Billing month as YYYY-MM.") String billingMonth,
    LocalDate dueDate,
    BigInteger originalCharges,
    BigInteger netAdjustments,
    BigInteger adjustedCharges,
    BigInteger netConfirmedReceipts,
    BigInteger outstanding,
    BigInteger credit) {

  public static DebtReportRowResponse from(DebtReportLine line) {
    return new DebtReportRowResponse(
        line.invoiceRef(),
        line.studentAccountId(),
        line.billingMonth().toString(),
        line.dueDate(),
        line.originalCharges(),
        line.netAdjustments(),
        line.adjustedCharges(),
        line.netConfirmedReceipts(),
        line.outstanding(),
        line.credit());
  }
}
