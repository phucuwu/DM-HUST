package vn.edu.hust.dmhust.modules.notification.application.debtreport;

import java.util.List;

/**
 * A flagged result (AC-S2-F17-006-06). {@code scope} is {@code INVOICE}, with the invoice
 * reference, or {@code REPORT}. {@code problem} is {@code INCOMPLETE} when 2.06 could not give a
 * complete balance, with its reasons, or {@code UNRECONCILED} when the rows do not sum to 2.06's
 * totals.
 */
public record DebtReportFlag(
    String scope, String invoiceRef, String problem, List<String> reasons) {

  public DebtReportFlag {
    reasons = List.copyOf(reasons);
  }

  /** A stable text of the flag, for the fingerprint. */
  public String canonical() {
    return scope + "|" + (invoiceRef == null ? "" : invoiceRef) + "|" + problem + "|" + reasons;
  }
}
