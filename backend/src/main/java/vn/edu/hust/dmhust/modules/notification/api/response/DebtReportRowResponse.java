package vn.edu.hust.dmhust.modules.notification.api.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigInteger;
import java.time.LocalDate;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.notification.application.debtreport.DebtReport;
import vn.edu.hust.dmhust.modules.notification.application.debtreport.DebtReportStudent;
import vn.edu.hust.dmhust.modules.notification.domain.DebtReportLine;

/**
 * One issued invoice at the report reference, in whole VND. The derived amounts are null for an
 * invoice whose balance is flagged.
 */
@Schema(name = "DebtReportRow")
public record DebtReportRowResponse(
    String invoiceRef,
    UUID studentAccountId,
    @Schema(description = "The Student ID; null when the student's label is not known.")
        String studentId,
    @Schema(description = "The student's full name; null when the label is not known.")
        String studentName,
    @Schema(description = "Billing month as YYYY-MM.") String billingMonth,
    LocalDate dueDate,
    BigInteger originalCharges,
    BigInteger netAdjustments,
    BigInteger adjustedCharges,
    BigInteger netConfirmedReceipts,
    BigInteger outstanding,
    BigInteger credit) {

  // TRACE: US-S2-F17-006 AC-S2-F17-006-01
  public static DebtReportRowResponse from(DebtReportLine line, DebtReport report) {
    var student = report.student(line.studentAccountId());
    return new DebtReportRowResponse(
        line.invoiceRef(),
        line.studentAccountId(),
        student.map(DebtReportStudent::studentId).orElse(null),
        student.map(DebtReportStudent::fullName).orElse(null),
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
