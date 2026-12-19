package vn.edu.hust.dmhust.modules.finance.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.*;
import io.swagger.v3.oas.annotations.media.*;
import java.time.*;
import java.util.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;
import vn.edu.hust.dmhust.modules.finance.application.billing.ReadMonthResultHandler;
import vn.edu.hust.dmhust.platform.error.*;
import vn.edu.hust.dmhust.platform.web.ApiResponse;

@RestController
@RequestMapping("/api/finance/billing-results")
@ConditionalOnProperty(name = "dms.finance.result-read-api.enabled", havingValue = "true")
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
public class FinanceBillingResultController {
  private final ReadMonthResultHandler reads;

  public FinanceBillingResultController(ReadMonthResultHandler reads) {
    this.reads = reads;
  }

  public enum State {
    PREVIEW,
    NO_CHARGE,
    ISSUED
  }

  @Schema(name = "FinanceMonthResult")
  @JsonInclude(JsonInclude.Include.ALWAYS)
  public record Detail(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID studentAccountId,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) LocalDate billingMonth,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1, maxLength = 128)
          String revision,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) State state,
      @Schema(
              requiredMode = Schema.RequiredMode.REQUIRED,
              types = {"string", "null"},
              format = "uuid")
          UUID invoiceId,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean complete,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "1") long historyCount) {}

  @Schema(name = "FinanceMonthResultRevision")
  @JsonInclude(JsonInclude.Include.ALWAYS)
  public record Revision(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID resultId,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1, maxLength = 128)
          String revision,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) State state,
      @Schema(
              requiredMode = Schema.RequiredMode.REQUIRED,
              types = {"string", "null"},
              format = "uuid")
          UUID sourceCorrectionId,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant recordedAt) {}

  @Schema(name = "FinanceMonthResultHistoryPage")
  public record Page(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<Revision> items,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "0") int page,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "1", maximum = "100") int size,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "0") long totalElements,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "0") long totalPages) {
    public Page {
      items = List.copyOf(items);
    }
  }

  @Operation(
      operationId = "readFinanceMonthResult",
      summary = "Read an actually recorded Finance month result")
  @GetMapping(value = "/{resultId}", produces = "application/json")
  // TRACE: US-S2-F15-001
  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F15-006 AC-S2-F15-006-04
  public ApiResponse<Detail> detail(
      @Parameter(schema = @Schema(format = "uuid")) @PathVariable String resultId) {
    var value = reads.detail(() -> uuid(resultId));
    var c = value.current();
    return ApiResponse.ok(
        new Detail(
            c.id(),
            c.studentAccountId(),
            c.billingMonth(),
            Long.toString(c.currentRevision().revision()),
            State.valueOf(c.state()),
            c.originalInvoiceId().orElse(null),
            value.complete(),
            c.historyCount()));
  }

  @Operation(
      operationId = "readFinanceMonthResultHistory",
      summary = "Read retained month-result revisions")
  @GetMapping(value = "/{resultId}/history", produces = "application/json")
  // TRACE: US-S2-F15-001
  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F15-006 AC-S2-F15-006-04
  public ApiResponse<Page> history(
      @Parameter(schema = @Schema(format = "uuid")) @PathVariable String resultId,
      @Parameter(
              schema =
                  @Schema(type = "integer", format = "int32", minimum = "0", defaultValue = "0"))
          @RequestParam(defaultValue = "0")
          String page,
      @Parameter(
              schema =
                  @Schema(type = "integer", minimum = "1", maximum = "100", defaultValue = "20"))
          @RequestParam(defaultValue = "20")
          String size) {
    var p =
        reads.history(() ->
            new ReadMonthResultHandler.Query(
                uuid(resultId),
                number(page, "page", 0, Integer.MAX_VALUE),
                number(size, "size", 1, 100)));
    return ApiResponse.ok(
        new Page(
            p.revisions().stream()
                .map(r ->
                    new Revision(
                        r.id(),
                        p.resultId(),
                        Long.toString(r.revision()),
                        State.valueOf(r.state()),
                        r.sourceCorrectionId(),
                        r.recordedAt()))
                .toList(),
            p.page(),
            p.size(),
            p.total(),
            p.total() / p.size() + (p.total() % p.size() == 0 ? 0 : 1)));
  }

  private static UUID uuid(String text) {
    if (!text.matches(
        "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}"))
      throw invalid("resultId");
    return UUID.fromString(text);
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
