package vn.edu.hust.dmhust.modules.notification.domain;

/**
 * The balance-status filter of the debt report (contracts/http-api.md §2). Without a status the
 * report shows {@link #OUTSTANDING} invoices only (AC-S2-F17-006-04).
 */
public enum DebtReportStatus {
  /** A positive outstanding amount. */
  OUTSTANDING,
  /** Neither outstanding nor in credit. */
  SETTLED,
  /** A separate credit. */
  CREDIT,
  /** Every issued invoice. */
  ALL
}
