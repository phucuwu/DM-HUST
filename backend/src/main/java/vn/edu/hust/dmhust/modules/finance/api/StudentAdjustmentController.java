package vn.edu.hust.dmhust.modules.finance.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.finance.application.billing.ReadPaymentHistoryHandler;
import vn.edu.hust.dmhust.modules.finance.application.billing.ReadPaymentHistoryHandler.BalanceUnavailableException;
import vn.edu.hust.dmhust.platform.web.ApiErrorResponse;
import vn.edu.hust.dmhust.platform.web.ApiResponse;

/** Where the notice of a posted adjustment leads: the student's own invoice (US-S2-F17-002). */
@RestController
public class StudentAdjustmentController {

  private final ReadPaymentHistoryHandler history;

  public StudentAdjustmentController(ReadPaymentHistoryHandler history) {
    this.history = history;
  }

  @Schema(
      name = "StudentAdjustmentInvoice",
      requiredProperties = {"invoiceId"},
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record AdjustmentInvoice(UUID invoiceId) {}

  @Schema(
      name = "StudentAdjustmentInvoiceEnvelope",
      requiredProperties = {"success", "data", "message"},
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record AdjustmentInvoiceEnvelope(
      @Schema(allowableValues = "true") boolean success,
      AdjustmentInvoice data,
      @Schema(types = {"string", "null"}) String message) {}

  @Operation(operationId = "readMyAdjustmentInvoice")
  @ApiResponses({
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "200",
        description = "The invoice of an owned adjustment",
        content = @Content(schema = @Schema(implementation = AdjustmentInvoiceEnvelope.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "400",
        description = "Invalid adjustment reference",
        content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "401",
        description = "Authentication required",
        content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "403",
        description = "Active approved student required",
        content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "404",
        description = "Adjustment not found",
        content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "500",
        description = "Unexpected server error",
        content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "503",
        description = "Authoritative invoice history unavailable",
        content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
  })
  // TRACE: US-S2-F17-002 AC-S2-F17-002-04 BR-AUTH-04
  @GetMapping(path = "/api/me/adjustments/{adjustmentId}/invoice", produces = "application/json")
  public ApiResponse<AdjustmentInvoice> readMyAdjustmentInvoice(@PathVariable UUID adjustmentId) {
    return ApiResponse.ok(new AdjustmentInvoice(history.readAdjustmentInvoice(adjustmentId)));
  }

  @ExceptionHandler(BalanceUnavailableException.class)
  public ResponseEntity<ApiErrorResponse> balanceUnavailable() {
    return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
        .body(
            ApiErrorResponse.of("PAYMENT_BALANCE_UNAVAILABLE", "Invoice balance is unavailable."));
  }
}
