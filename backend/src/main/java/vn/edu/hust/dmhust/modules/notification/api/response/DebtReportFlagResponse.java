package vn.edu.hust.dmhust.modules.notification.api.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import vn.edu.hust.dmhust.modules.notification.application.debtreport.DebtReportFlag;

/** An incomplete or unreconciled result. */
@Schema(name = "DebtReportFlag")
public record DebtReportFlagResponse(
    @Schema(description = "INVOICE or REPORT.") String scope,
    @Schema(description = "The invoice reference of an INVOICE flag.") String invoiceRef,
    @Schema(description = "INCOMPLETE or UNRECONCILED.") String problem,
    List<String> reasons) {

  public DebtReportFlagResponse {
    reasons = List.copyOf(reasons);
  }

  public static DebtReportFlagResponse from(DebtReportFlag flag) {
    return new DebtReportFlagResponse(
        flag.scope(), flag.invoiceRef(), flag.problem(), flag.reasons());
  }
}
