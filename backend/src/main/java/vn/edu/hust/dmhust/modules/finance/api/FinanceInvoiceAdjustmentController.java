package vn.edu.hust.dmhust.modules.finance.api;

import io.swagger.v3.oas.annotations.*;
import io.swagger.v3.oas.annotations.media.*;
import jakarta.servlet.http.HttpServletRequest;
import java.math.BigInteger;
import java.time.*;
import java.util.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;
import tools.jackson.core.*;
import tools.jackson.databind.*;
import vn.edu.hust.dmhust.modules.finance.application.billing.ManageInvoiceAdjustmentResourceHandler;
import vn.edu.hust.dmhust.platform.error.*;
import vn.edu.hust.dmhust.platform.web.ApiResponse;

/**
 * Offered invoice adjustment write (http-api.md, {@code FINANCE_CHARGE_ADJUST}). Off unless {@code
 * dms.finance.adjustment-write-api.enabled=true}, like every other Finance route.
 */
@RestController
@RequestMapping("/api/finance/invoices")
@ConditionalOnProperty(name = "dms.finance.adjustment-write-api.enabled", havingValue = "true")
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
      description = "FORBIDDEN or CSRF_INVALID",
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
      responseCode = "409",
      description = "IDEMPOTENCY_CONFLICT, REVISION_CONFLICT or CORRECTION_CONFLICT",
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
public final class FinanceInvoiceAdjustmentController {
  private static final String UUID_TEXT =
      "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}";
  private static final String DELTA = "^(?:0|-?[1-9][0-9]{0,27})$";

  @Schema(
      name = "FinanceAdjustmentCreate",
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record Create(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1, maxLength = 128)
          String expectedRevision,
      @Schema(
              requiredMode = Schema.RequiredMode.REQUIRED,
              format = "uuid",
              description =
                  "UUID sourceCorrectionId; one origin correction may affect many invoices, once"
                      + " per invoice.")
          UUID sourceCorrectionReference,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, format = "date") LocalDate serviceMonth,
      @Schema(
              requiredMode = Schema.RequiredMode.REQUIRED,
              pattern = DELTA,
              description = "Signed whole VND, absolute <=28 digits.")
          String deltaVnd,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1, maxLength = 1000)
          String reason,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, format = "uuid") UUID requestId) {}

  @Schema(name = "FinanceAdjustmentEnvelope")
  public record Envelope(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean success,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) FinanceInvoiceController.Adjustment data,
      @Schema(
              requiredMode = Schema.RequiredMode.REQUIRED,
              types = {"string", "null"})
          String message) {}

  private final ManageInvoiceAdjustmentResourceHandler adjustments;
  private final ObjectReader json;

  public FinanceInvoiceAdjustmentController(
      ManageInvoiceAdjustmentResourceHandler adjustments, ObjectMapper mapper) {
    this.adjustments = adjustments;
    json =
        mapper
            .readerFor(JsonNode.class)
            .with(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
  }

  @Operation(
      operationId = "postFinanceInvoiceAdjustment",
      summary = "Post the server-recalculated, reasoned adjustment linked to a source correction")
  @io.swagger.v3.oas.annotations.parameters.RequestBody(
      required = true,
      content = @Content(schema = @Schema(implementation = Create.class)))
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Posted adjustment, or the original request replay",
      content = @Content(schema = @Schema(implementation = Envelope.class)))
  @PostMapping(
      value = "/{invoiceId}/adjustments",
      consumes = "application/json",
      produces = "application/json")
  // TRACE: US-S2-F15-001 US-S2-F15-007 AC-S2-F15-001-01 AC-S2-F15-001-03 AC-S2-F15-007-01
  // AC-S2-F15-007-02 BR-AUTH-03 BR-AUTH-04 BR-RT-03
  public ApiResponse<FinanceInvoiceController.Adjustment> adjust(
      @Parameter(schema = @Schema(format = "uuid")) @PathVariable String invoiceId,
      @Parameter(hidden = true) HttpServletRequest request) {
    var posted = adjustments.adjustStream(request::getInputStream, body -> parse(invoiceId, body));
    return ApiResponse.ok(
        new FinanceInvoiceController.Adjustment(
            posted.id(),
            posted.invoiceId(),
            posted.postedAt(),
            posted.deltaVnd(),
            posted.reason(),
            posted.revision()));
  }

  private ManageInvoiceAdjustmentResourceHandler.Adjust parse(String invoiceId, String body) {
    if (!invoiceId.matches(UUID_TEXT)) throw invalid("invoiceId");
    try {
      JsonNode node = json.readValue(body);
      if (node == null
          || !node.isObject()
          || !new HashSet<>(node.propertyNames())
              .equals(
                  Set.of(
                      "expectedRevision",
                      "sourceCorrectionReference",
                      "serviceMonth",
                      "deltaVnd",
                      "reason",
                      "requestId"))) throw invalid("body");
      var revision = text(node, "expectedRevision");
      if (!revision.matches("[1-9][0-9]{0,17}")) throw invalid("expectedRevision");
      var month = text(node, "serviceMonth");
      if (!month.matches("[0-9]{4}-[0-9]{2}-01")) throw invalid("serviceMonth");
      var delta = text(node, "deltaVnd");
      // A zero adjustment is no adjustment: nothing would be posted.
      if (!delta.matches(DELTA) || delta.equals("0")) throw invalid("deltaVnd");
      var reason = text(node, "reason");
      if (reason.isBlank() || reason.codePointCount(0, reason.length()) > 1000)
        throw invalid("reason");
      return new ManageInvoiceAdjustmentResourceHandler.Adjust(
          UUID.fromString(invoiceId),
          uuid(node, "requestId"),
          Long.parseLong(revision),
          uuid(node, "sourceCorrectionReference"),
          LocalDate.parse(month),
          new BigInteger(delta),
          reason);
    } catch (JacksonException | DateTimeException | NumberFormatException malformed) {
      throw invalid("body");
    }
  }

  private static UUID uuid(JsonNode node, String field) {
    String value = text(node, field);
    if (!value.matches(UUID_TEXT)) throw invalid(field);
    return UUID.fromString(value);
  }

  private static String text(JsonNode node, String field) {
    var value = node.get(field);
    if (value == null || !value.isString()) throw invalid(field);
    return value.asText();
  }

  private static DomainException invalid(String field) {
    return DomainException.validation(
        List.of(new ValidationError(field, "INVALID", "Invalid " + field + ".")));
  }
}
