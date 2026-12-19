package vn.edu.hust.dmhust.modules.notification.application.debtreport;

import java.util.List;

/**
 * What the report covers (AC-S2-F17-006-01): whether 2.06 confirmed the whole filtered set, the
 * source problems it named otherwise, the ledger revision read and the number of invoices.
 */
public record DebtReportCoverage(
    boolean complete, List<String> reasons, long sourceRevision, long invoiceCount) {

  public DebtReportCoverage {
    reasons = List.copyOf(reasons);
  }
}
