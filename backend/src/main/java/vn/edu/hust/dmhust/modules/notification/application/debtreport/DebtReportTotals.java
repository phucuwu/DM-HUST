package vn.edu.hust.dmhust.modules.notification.application.debtreport;

import java.math.BigInteger;

/**
 * The report totals in whole VND (AC-S2-F17-006-03, 006-05). Outstanding counts positive
 * outstanding amounts only; credit stays separate. Every amount is {@code null} when the report is
 * flagged: no final reconciled total is given for it (AC-S2-F17-006-06).
 */
public record DebtReportTotals(BigInteger outstanding, BigInteger overdue, BigInteger credit) {

  /** The withheld totals of a flagged report. */
  public static DebtReportTotals withheld() {
    return new DebtReportTotals(null, null, null);
  }
}
