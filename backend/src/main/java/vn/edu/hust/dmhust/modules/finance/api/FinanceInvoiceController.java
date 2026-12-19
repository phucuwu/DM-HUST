package vn.edu.hust.dmhust.modules.finance.api;

import io.swagger.v3.oas.annotations.*;
import io.swagger.v3.oas.annotations.media.*;
import java.time.Instant;
import java.util.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;
import vn.edu.hust.dmhust.modules.finance.application.billing.ReadInvoiceAdjustmentHandler;
import vn.edu.hust.dmhust.modules.finance.application.port.read.AdjustmentAtReadRepository;
import vn.edu.hust.dmhust.platform.error.*;
import vn.edu.hust.dmhust.platform.web.ApiResponse;

@RestController
@RequestMapping("/api/finance/invoices")
@ConditionalOnProperty(
    name = {"dms.finance.reference-api.enabled", "dms.finance.adjustment-read-api.enabled"},
    havingValue = "true")
@io.swagger.v3.oas.annotations.responses.ApiResponses({
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "400",
      description = "VALIDATION_FAILED",
      content =
          @Content(
              schema =
                  @Schema(
                      implementation = vn.edu.hust.dmhust.platform.web.ApiErrorResponse.class))),
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "401",
      description = "AUTH_REQUIRED",
      content =
          @Content(
              schema =
                  @Schema(
                      implementation = vn.edu.hust.dmhust.platform.web.ApiErrorResponse.class))),
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "403",
      description = "FORBIDDEN",
      content =
          @Content(
              schema =
                  @Schema(
                      implementation = vn.edu.hust.dmhust.platform.web.ApiErrorResponse.class))),
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "404",
      description = "NOT_FOUND",
      content =
          @Content(
              schema =
                  @Schema(
                      implementation = vn.edu.hust.dmhust.platform.web.ApiErrorResponse.class))),
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "500",
      description = "INTERNAL_ERROR",
      content =
          @Content(
              schema =
                  @Schema(implementation = vn.edu.hust.dmhust.platform.web.ApiErrorResponse.class)))
})
public class FinanceInvoiceController {
  @Schema(name = "FinanceAdjustment")
  public record Adjustment(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID invoiceId,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant postedAt,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, pattern = "^(?:0|-?[1-9][0-9]{0,27})$")
          String deltaVnd,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1, maxLength = 1000)
          String reason,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1, maxLength = 128)
          String revision) {}

  @Schema(name = "FinanceAdjustmentPage")
  public record Page(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<Adjustment> items,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "0") int page,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "1", maximum = "100") int size,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "0") long totalElements,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "0") long totalPages,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
          FinanceBalanceReferenceController.Reference financialReference) {
    public Page {
      items = List.copyOf(items);
    }
  }

  @Schema(name = "FinanceAdjustmentPageEnvelope")
  public record PageEnvelope(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean success,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Page data,
      @Schema(
              requiredMode = Schema.RequiredMode.REQUIRED,
              types = {"string", "null"})
          String message) {}

  private final ReadInvoiceAdjustmentHandler reads;

  public FinanceInvoiceController(ReadInvoiceAdjustmentHandler reads) {
    this.reads = reads;
  }

  @Operation(
      operationId = "listFinanceInvoiceAdjustments",
      summary = "Read posted adjustments at one retained financial cut")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Posted adjustment history at one retained cut",
      content =
          @Content(
              mediaType = "application/json",
              schema = @Schema(implementation = PageEnvelope.class)))
  @GetMapping(value = "/{invoiceId}/adjustments", produces = "application/json")
  // TRACE: US-S2-F15-001
  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F15-007 AC-S2-F15-007-01
  // TRACE: US-S2-F15-008 AC-S2-F15-008-03
  public ApiResponse<Page> adjustments(
      @Parameter(schema = @Schema(format = "uuid")) @PathVariable String invoiceId,
      @Parameter(
              schema =
                  @Schema(type = "integer", format = "int32", minimum = "0", defaultValue = "0"))
          @RequestParam(defaultValue = "0")
          String page,
      @Parameter(
              schema =
                  @Schema(type = "integer", minimum = "1", maximum = "100", defaultValue = "20"))
          @RequestParam(defaultValue = "20")
          String size,
      @Parameter(
              schema =
                  @Schema(
                      allowableValues = {"postedAt,asc", "postedAt,desc", "id,asc"},
                      defaultValue = "postedAt,asc"))
          @RequestParam(defaultValue = "postedAt,asc")
          String sort,
      @Parameter(schema = @Schema(format = "uuid")) @RequestParam(required = false)
          String referenceId) {
    var value =
        reads.read(() ->
            new ReadInvoiceAdjustmentHandler.Query(
                uuid(invoiceId, "invoiceId"),
                number(page, "page", 0, Integer.MAX_VALUE),
                number(size, "size", 1, 100),
                sort(sort),
                referenceId == null ? null : uuid(referenceId, "referenceId")));
    var p = value.page();
    var r = value.reference();
    return ApiResponse.ok(
        new Page(
            p.adjustments().stream()
                .map(a ->
                    new Adjustment(
                        a.id(),
                        a.invoiceId(),
                        a.postedAt(),
                        a.amount().toString(),
                        a.reason(),
                        Long.toString(a.ledgerRevision())))
                .toList(),
            p.page(),
            p.size(),
            p.total(),
            p.total() / p.size() + (p.total() % p.size() == 0 ? 0 : 1),
            new FinanceBalanceReferenceController.Reference(
                r.id(), r.asOf(), Long.toString(r.ledgerRevision()))));
  }

  private static AdjustmentAtReadRepository.Sort sort(String value) {
    return switch (value) {
      case "postedAt,asc" -> AdjustmentAtReadRepository.Sort.POSTED_ASC;
      case "postedAt,desc" -> AdjustmentAtReadRepository.Sort.POSTED_DESC;
      case "id,asc" -> AdjustmentAtReadRepository.Sort.ID_ASC;
      default -> throw invalid("sort");
    };
  }

  private static UUID uuid(String value, String field) {
    if (!value.matches(
        "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}"))
      throw invalid(field);
    return UUID.fromString(value);
  }

  private static int number(String text, String field, int min, int max) {
    try {
      if (!text.matches("[0-9]{1,10}")) throw invalid(field);
      int n = Integer.parseInt(text);
      if (n < min || n > max) throw invalid(field);
      return n;
    } catch (NumberFormatException bad) {
      throw invalid(field);
    }
  }

  private static DomainException invalid(String field) {
    return DomainException.validation(
        List.of(new ValidationError(field, "INVALID", "Invalid " + field + ".")));
  }
}
