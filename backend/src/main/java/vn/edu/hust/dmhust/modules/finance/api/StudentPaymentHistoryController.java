package vn.edu.hust.dmhust.modules.finance.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.finance.api.PaymentClaimController.ClaimResponse;
import vn.edu.hust.dmhust.modules.finance.application.billing.ReadPaymentHistoryHandler;
import vn.edu.hust.dmhust.modules.finance.application.billing.ReadPaymentHistoryHandler.BalanceUnavailableException;
import vn.edu.hust.dmhust.modules.finance.application.billing.ReadPaymentHistoryHandler.Settlement;
import vn.edu.hust.dmhust.modules.finance.application.billing.ReadPaymentHistoryHandler.Summary;
import vn.edu.hust.dmhust.modules.finance.application.port.read.InvoiceSnapshotReadRepository.Sort;
import vn.edu.hust.dmhust.modules.finance.application.port.read.PaymentHistoryReadRepository.InvoiceEffect;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.web.ApiErrorResponse;
import vn.edu.hust.dmhust.platform.web.ApiResponse;
import vn.edu.hust.dmhust.platform.web.PageResponse;

@RestController
public class StudentPaymentHistoryController {
  private static final String MONEY = "^(0|[1-9][0-9]{0,27})$";
  private static final String SIGNED_MONEY = "^(0|-?[1-9][0-9]{0,27})$";
  private final ReadPaymentHistoryHandler history;

  public StudentPaymentHistoryController(ReadPaymentHistoryHandler history) {
    this.history = history;
  }

  /** The published shape of one {@link InvoiceEffect}. */
  @Schema(
      name = "StudentInvoiceEffect",
      requiredProperties = {"invoiceId", "effect"},
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record InvoiceEffectRow(
      UUID invoiceId, @Schema(allowableValues = {"CREDITED", "REVERSED"}) String effect) {}

  @Schema(
      name = "StudentInvoiceEffectsEnvelope",
      requiredProperties = {"success", "data", "message"},
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record InvoiceEffectsEnvelope(
      @Schema(allowableValues = "true") boolean success,
      List<InvoiceEffectRow> data,
      @Schema(types = {"string", "null"}) String message) {
    public InvoiceEffectsEnvelope {
      data = List.copyOf(data);
    }
  }

  @Operation(operationId = "readMyPaymentActionInvoices")
  @ApiResponses({
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "200",
        description = "Owned invoice effects",
        content = @Content(schema = @Schema(implementation = InvoiceEffectsEnvelope.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "400",
        description = "Invalid invoice reference",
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
        description = "Invoice not found",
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
  // TRACE: US-S2-F16-006 AC-S2-F16-006-02 BR-S2-NOT-01 BR-S2-NOT-02
  @GetMapping(path = "/api/me/payment-actions/{actionId}/invoices", produces = "application/json")
  public ApiResponse<List<InvoiceEffect>> readMyPaymentActionInvoices(@PathVariable UUID actionId) {
    return ApiResponse.ok(history.readActionInvoices(actionId));
  }

  /** The published shape of one row of {@code listMyInvoices}: a {@link Summary}. */
  @Schema(
      name = "StudentInvoiceSummary",
      requiredProperties = {
        "id",
        "invoiceReference",
        "issuedAt",
        "dueDate",
        "settlement",
        "originalVnd",
        "adjustedVnd",
        "netConfirmedVnd",
        "outstandingVnd",
        "creditVnd",
        "overdue"
      },
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record InvoiceSummary(
      UUID id,
      String invoiceReference,
      Instant issuedAt,
      LocalDate dueDate,
      Settlement settlement,
      @Schema(pattern = MONEY) String originalVnd,
      @Schema(pattern = MONEY) String adjustedVnd,
      @Schema(pattern = MONEY) String netConfirmedVnd,
      @Schema(pattern = MONEY) String outstandingVnd,
      @Schema(pattern = MONEY) String creditVnd,
      boolean overdue) {}

  @Schema(
      name = "StudentInvoicePage",
      requiredProperties = {"items", "page", "size", "totalElements", "totalPages"},
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record InvoicePage(
      List<InvoiceSummary> items,
      @Schema(minimum = "0") int page,
      @Schema(minimum = "1", maximum = "100") int size,
      @Schema(minimum = "0") long totalElements,
      @Schema(minimum = "0") int totalPages) {
    public InvoicePage {
      items = List.copyOf(items);
    }
  }

  @Schema(
      name = "StudentInvoicePageEnvelope",
      requiredProperties = {"success", "data", "message"},
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record InvoicePageEnvelope(
      @Schema(allowableValues = "true") boolean success,
      InvoicePage data,
      @Schema(types = {"string", "null"}) String message) {}

  @Operation(operationId = "listMyInvoices")
  @ApiResponses({
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "200",
        description = "Owned invoice page",
        content = @Content(schema = @Schema(implementation = InvoicePageEnvelope.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "400",
        description = "Invalid query",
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
        responseCode = "500",
        description = "Unexpected server error",
        content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "503",
        description = "Authoritative balance unavailable",
        content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
  })
  // TRACE: US-S2-F16-001 AC-S2-F16-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-195 BR-S2-PAY-02
  @GetMapping(path = "/api/me/invoices", produces = "application/json")
  public ApiResponse<PageResponse<Summary>> listMyInvoices(
      @Parameter(schema = @Schema(type = "integer", minimum = "0", defaultValue = "0"))
          @RequestParam(defaultValue = "0")
          int page,
      @Parameter(
              schema =
                  @Schema(type = "integer", minimum = "1", maximum = "100", defaultValue = "20"))
          @RequestParam(defaultValue = "20")
          int size,
      @Parameter(
              schema =
                  @Schema(
                      defaultValue = "issuedAt,desc",
                      allowableValues = {"issuedAt,asc", "issuedAt,desc", "id,asc", "id,desc"}))
          @RequestParam(defaultValue = "issuedAt,desc")
          String sort) {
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

  @Schema(
      name = "Detail",
      requiredProperties = {
        "id",
        "invoiceReference",
        "issuedAt",
        "dueDate",
        "settlement",
        "originalVnd",
        "adjustedVnd",
        "netConfirmedVnd",
        "outstandingVnd",
        "creditVnd",
        "overdue",
        "lines",
        "adjustments",
        "postings",
        "claims"
      },
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record InvoiceDetail(
      UUID id,
      String invoiceReference,
      Instant issuedAt,
      LocalDate dueDate,
      Settlement settlement,
      @Schema(pattern = MONEY) String originalVnd,
      @Schema(pattern = MONEY) String adjustedVnd,
      @Schema(pattern = MONEY) String netConfirmedVnd,
      @Schema(pattern = MONEY) String outstandingVnd,
      @Schema(pattern = MONEY) String creditVnd,
      boolean overdue,
      List<Line> lines,
      List<Adjustment> adjustments,
      List<Posting> postings,
      List<ClaimResponse> claims) {
    public InvoiceDetail {
      lines = List.copyOf(lines);
      adjustments = List.copyOf(adjustments);
      postings = List.copyOf(postings);
      claims = List.copyOf(claims);
    }
  }

  @Schema(
      requiredProperties = {"id", "label", "amountVnd"},
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record Line(UUID id, String label, @Schema(pattern = MONEY) String amountVnd) {}

  @Schema(
      requiredProperties = {"id", "postedAt", "deltaVnd", "reason"},
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record Adjustment(
      UUID id, Instant postedAt, @Schema(pattern = SIGNED_MONEY) String deltaVnd, String reason) {}

  @JsonInclude(JsonInclude.Include.ALWAYS)
  @Schema(
      name = "Posting",
      requiredProperties = {"id", "postedAt", "kind", "deltaVnd", "priorPostingId"},
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record Posting(
      UUID id,
      Instant postedAt,
      @Schema(allowableValues = {"CONFIRM", "REVERSAL", "CORRECTED_POSTING"}) String kind,
      @Schema(pattern = SIGNED_MONEY) String deltaVnd,
      @Schema(
              types = {"string", "null"},
              format = "uuid")
          UUID priorPostingId) {}

  @Schema(
      name = "DetailResponse",
      requiredProperties = {"success", "data", "message"},
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record DetailEnvelope(
      @Schema(allowableValues = {"true"}) boolean success,
      InvoiceDetail data,
      @Schema(types = {"string", "null"}) String message) {}

  @Operation(operationId = "readMyInvoice")
  @ApiResponses({
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "200",
        description = "Owned invoice with payment history",
        content = @Content(schema = @Schema(implementation = DetailEnvelope.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "400",
        description = "Invalid invoice reference",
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
        description = "Invoice not found",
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
  // TRACE: US-S2-F16-001 AC-S2-F16-001-01 BR-AUTH-03 BR-AUTH-04 BR-AUTH-195 BR-S2-PAY-02
  // TRACE: US-S2-F16-001 AC-S2-F16-001-02 BR-AUTH-03 BR-AUTH-04 BR-AUTH-195 BR-S2-NOT-02
  @GetMapping(path = "/api/me/invoices/{id}", produces = "application/json")
  public ApiResponse<InvoiceDetail> readMyInvoice(@PathVariable UUID id) {
    var detail = history.read(id);
    var summary = detail.summary();
    return ApiResponse.ok(
        new InvoiceDetail(
            summary.id(),
            summary.invoiceReference(),
            summary.issuedAt(),
            summary.dueDate(),
            summary.settlement(),
            summary.originalVnd(),
            summary.adjustedVnd(),
            summary.netConfirmedVnd(),
            summary.outstandingVnd(),
            summary.creditVnd(),
            summary.overdue(),
            detail.lines().stream()
                .map(line -> new Line(line.id(), line.label(), line.amountVnd()))
                .toList(),
            detail.adjustments().stream()
                .map(adjustment ->
                    new Adjustment(
                        adjustment.id(),
                        adjustment.postedAt(),
                        adjustment.deltaVnd().toString(),
                        adjustment.reason()))
                .toList(),
            detail.postings().stream()
                .map(posting ->
                    new Posting(
                        posting.id(),
                        posting.postedAt(),
                        posting.kind(),
                        posting.deltaVnd().toString(),
                        posting.priorPostingId()))
                .toList(),
            detail.claims().stream().map(ClaimResponse::from).toList()));
  }

  @ExceptionHandler(BalanceUnavailableException.class)
  public ResponseEntity<ApiErrorResponse> balanceUnavailable() {
    return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
        .body(
            ApiErrorResponse.of("PAYMENT_BALANCE_UNAVAILABLE", "Invoice balance is unavailable."));
  }
}
