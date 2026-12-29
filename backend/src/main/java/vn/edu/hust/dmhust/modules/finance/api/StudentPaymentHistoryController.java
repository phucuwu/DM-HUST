package vn.edu.hust.dmhust.modules.finance.api;

import io.swagger.v3.oas.annotations.Operation;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.finance.application.billing.ReadPaymentHistoryHandler;
import vn.edu.hust.dmhust.modules.finance.application.billing.ReadPaymentHistoryHandler.BalanceUnavailableException;
import vn.edu.hust.dmhust.modules.finance.application.billing.ReadPaymentHistoryHandler.Summary;
import vn.edu.hust.dmhust.modules.finance.application.port.read.InvoiceSnapshotReadRepository.Sort;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.web.ApiErrorResponse;
import vn.edu.hust.dmhust.platform.web.ApiResponse;
import vn.edu.hust.dmhust.platform.web.PageResponse;

@RestController
public class StudentPaymentHistoryController {
  private final ReadPaymentHistoryHandler history;

  public StudentPaymentHistoryController(ReadPaymentHistoryHandler history) {
    this.history = history;
  }

  // TRACE: US-S2-F16-001 AC-S2-F16-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-195 BR-S2-PAY-02
  @Operation(operationId = "listMyInvoices")
  @GetMapping(path = "/api/me/invoices", produces = "application/json")
  public ApiResponse<PageResponse<Summary>> listMyInvoices(
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size,
      @RequestParam(defaultValue = "issuedAt,desc") String sort) {
    if (page < 0 || size < 1 || size > 100) {
      throw DomainException.validation(List.of());
    }
    Sort order =
        switch (sort) {
          case "issuedAt,asc" -> Sort.ISSUED_ASC;
          case "issuedAt,desc" -> Sort.ISSUED_DESC;
          case "id,asc" -> Sort.ID_ASC;
          case "id,desc" -> Sort.ID_DESC;
          default -> throw DomainException.validation(List.of());
        };
    var result = history.list(page, size, order);
    int totalPages = Math.toIntExact(result.total() / size + (result.total() % size == 0 ? 0 : 1));
    return ApiResponse.ok(
        new PageResponse<>(
            result.items(), result.page(), result.size(), result.total(), totalPages));
  }

  @ExceptionHandler(BalanceUnavailableException.class)
  public ResponseEntity<ApiErrorResponse> balanceUnavailable() {
    return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
        .body(
            ApiErrorResponse.of("PAYMENT_BALANCE_UNAVAILABLE", "Invoice balance is unavailable."));
  }
}
