package vn.edu.hust.dmhust.modules.notification.domain;

import java.math.BigInteger;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Objects;
import java.util.UUID;

/**
 * One issued invoice of the debt report at its reference, in whole VND with the arbitrary precision
 * of 2.06's amounts (AC-S2-F17-006-01). The derived amounts are {@code null} exactly when 2.06
 * could not give a complete, reconciled balance for the invoice (AC-S2-F17-006-06): the report then
 * flags it and gives no total for it.
 */
public record DebtReportLine(
    UUID invoiceId,
    String invoiceRef,
    UUID studentAccountId,
    YearMonth billingMonth,
    LocalDate dueDate,
    BigInteger originalCharges,
    BigInteger netAdjustments,
    BigInteger adjustedCharges,
    BigInteger netConfirmedReceipts,
    BigInteger outstanding,
    BigInteger credit) {

  public DebtReportLine {
    Objects.requireNonNull(invoiceId, "invoiceId");
    Objects.requireNonNull(invoiceRef, "invoiceRef");
    Objects.requireNonNull(studentAccountId, "studentAccountId");
    Objects.requireNonNull(billingMonth, "billingMonth");
    Objects.requireNonNull(dueDate, "dueDate");
    Objects.requireNonNull(originalCharges, "originalCharges");
    boolean anyNull =
        netAdjustments == null
            || adjustedCharges == null
            || netConfirmedReceipts == null
            || outstanding == null
            || credit == null;
    boolean anyPresent =
        netAdjustments != null
            || adjustedCharges != null
            || netConfirmedReceipts != null
            || outstanding != null
            || credit != null;
    if (anyNull && anyPresent) {
      throw new IllegalArgumentException("A line has all derived amounts or none");
    }
  }

  /** Whether 2.06 gave a complete, reconciled balance for this invoice. */
  public boolean complete() {
    return outstanding != null;
  }

  /**
   * Whether the invoice is overdue on {@code businessDate}: its positive outstanding amount stays
   * due through its due date in the business zone and is overdue from the next day (the 2.06
   * due-date boundary, AC-S2-F17-006-03).
   */
  // TRACE: US-S2-F17-006 AC-S2-F17-006-03 AC-S2-F15-007-03
  public boolean overdueOn(LocalDate businessDate) {
    return complete() && outstanding.signum() > 0 && businessDate.isAfter(dueDate);
  }
}
