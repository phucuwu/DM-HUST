package vn.edu.hust.dmhust.modules.notification.api.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.notification.application.debtreport.DebtReportFilters;

/** The filters the report applied; null for a filter not used. */
@Schema(name = "DebtReportFilters")
public record DebtReportFiltersResponse(
    @Schema(description = "The student's account id.") UUID studentId,
    @Schema(description = "Billing month as YYYY-MM.") String billingMonth,
    List<String> status) {

  public DebtReportFiltersResponse {
    status = List.copyOf(status);
  }

  public static DebtReportFiltersResponse from(DebtReportFilters filters) {
    return new DebtReportFiltersResponse(
        filters.studentAccountId(),
        filters.billingMonth() == null ? null : filters.billingMonth().toString(),
        filters.statuses().stream().map(Enum::name).toList());
  }
}
