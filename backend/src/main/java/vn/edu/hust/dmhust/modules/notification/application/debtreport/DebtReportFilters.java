package vn.edu.hust.dmhust.modules.notification.application.debtreport;

import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.notification.domain.DebtReportStatus;

/** The filters a report applied, as labelled on it (AC-S2-F17-006-01). */
public record DebtReportFilters(
    UUID studentAccountId, YearMonth billingMonth, List<DebtReportStatus> statuses) {

  public DebtReportFilters {
    statuses = List.copyOf(statuses);
  }

  /** A stable text of the filters, for the fingerprint. */
  public String canonical() {
    return "student="
        + (studentAccountId == null ? "" : studentAccountId)
        + ";month="
        + (billingMonth == null ? "" : billingMonth)
        + ";status="
        + String.join(",", statuses.stream().map(Enum::name).toList());
  }
}
