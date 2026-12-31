package vn.edu.hust.dmhust.modules.finance.api;

import io.swagger.v3.oas.annotations.*;
import io.swagger.v3.oas.annotations.media.*;
import jakarta.servlet.http.HttpServletRequest;
import java.util.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;
import tools.jackson.core.*;
import tools.jackson.databind.*;
import vn.edu.hust.dmhust.modules.finance.application.billing.ManageMonthResultReopenResourceHandler;
import vn.edu.hust.dmhust.modules.finance.application.billing.ManageResidencyCorrectionResourceHandler;
import vn.edu.hust.dmhust.platform.error.*;
import vn.edu.hust.dmhust.platform.web.ApiResponse;

/**
 * Offered month-result reopen write (http-api.md, {@code FINANCE_CHARGE_ADJUST}). Off unless {@code
 * dms.finance.result-reopen-api.enabled=true}, like every other Finance route. The response has the
 * offered {@code Batch} shape for the single reopened result; its case lines are not projected (the
 * retained lines stay readable through the invoice and result history reads).
 */
@RestController
@RequestMapping("/api/finance/billing-results")
@ConditionalOnProperty(name = "dms.finance.result-reopen-api.enabled", havingValue = "true")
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
public final class FinanceBillingResultReopenController {
  private static final String UUID_TEXT =
      "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}";

  @Schema(
      name = "FinanceResultReopenCreate",
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record Create(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1, maxLength = 128)
          String expectedRevision,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, format = "uuid")
          UUID sourceCorrectionReference,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1, maxLength = 1000)
          String reason,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, format = "uuid") UUID requestId) {}

  @Schema(name = "FinanceResultReopenCase")
  public record Case(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, format = "uuid") UUID studentAccountId,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean complete,
      @ArraySchema(
              arraySchema = @Schema(requiredMode = Schema.RequiredMode.REQUIRED),
              schema = @Schema(implementation = Object.class))
          List<Object> lines,
      @Schema(
              requiredMode = Schema.RequiredMode.REQUIRED,
              types = {"string", "null"})
          String totalVnd,
      @ArraySchema(arraySchema = @Schema(requiredMode = Schema.RequiredMode.REQUIRED))
          List<String> reasons) {
    public Case {
      lines = List.copyOf(lines);
      reasons = List.copyOf(reasons);
    }
  }

  @Schema(name = "FinanceResultReopenBatch")
  public record Batch(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, format = "uuid") UUID id,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1, maxLength = 128)
          String revision,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean ready,
      @ArraySchema(
              arraySchema = @Schema(requiredMode = Schema.RequiredMode.REQUIRED),
              schema = @Schema(implementation = Case.class))
          List<Case> cases) {
    public Batch {
      cases = List.copyOf(cases);
    }
  }

  @Schema(name = "FinanceResultReopenEnvelope")
  public record Envelope(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean success,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Batch data,
      @Schema(
              requiredMode = Schema.RequiredMode.REQUIRED,
              types = {"string", "null"})
          String message) {}

  private final ManageMonthResultReopenResourceHandler reopens;
  private final ObjectReader json;

  @Schema(
      name = "FinanceResidencyCorrectionCreate",
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record ResidencyCorrection(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1, maxLength = 128)
          String expectedRevision,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, format = "uuid") UUID sourceCorrectionId,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, format = "uuid") UUID evidenceReference,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1, maxLength = 1000)
          String reason,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, format = "uuid") UUID requestId) {}

  private final ManageResidencyCorrectionResourceHandler residency;

  public FinanceBillingResultReopenController(
      ManageMonthResultReopenResourceHandler reopens,
      ManageResidencyCorrectionResourceHandler residency,
      ObjectMapper mapper) {
    this.reopens = reopens;
    this.residency = residency;
    json =
        mapper
            .readerFor(JsonNode.class)
            .with(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
  }

  @Operation(
      operationId = "reopenFinanceMonthResult",
      summary = "Reopen a completed month result, keeping its original basis")
  @io.swagger.v3.oas.annotations.parameters.RequestBody(
      required = true,
      content = @Content(schema = @Schema(implementation = Create.class)))
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Reopened result, or the original request replay",
      content = @Content(schema = @Schema(implementation = Envelope.class)))
  @PostMapping(
      value = "/{resultId}/reopen",
      consumes = "application/json",
      produces = "application/json")
  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 AC-S2-F15-007-01 BR-AUTH-03 BR-AUTH-04
  // TRACE: AC-S2-F15-009-02
  public ApiResponse<Batch> reopen(
      @Parameter(schema = @Schema(format = "uuid")) @PathVariable String resultId,
      @Parameter(hidden = true) HttpServletRequest request) {
    return response(reopens.reopenStream(request::getInputStream, body -> parse(resultId, body)));
  }

  @Operation(
      operationId = "correctFinanceMonthResidency",
      summary = "Record a late or corrected residency of a month and post the difference")
  @io.swagger.v3.oas.annotations.parameters.RequestBody(
      required = true,
      content = @Content(schema = @Schema(implementation = ResidencyCorrection.class)))
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Corrected result with its recalculated total, or the original request replay",
      content = @Content(schema = @Schema(implementation = Envelope.class)))
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "409",
      description =
          "IDEMPOTENCY_CONFLICT, REVISION_CONFLICT, CORRECTION_CONFLICT or CONCURRENT_RETRY",
      content =
          @Content(
              schema =
                  @Schema(implementation = vn.edu.hust.dmhust.platform.web.ApiErrorResponse.class)))
  @PostMapping(
      value = "/{resultId}/residency-corrections",
      consumes = "application/json",
      produces = "application/json")
  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 AC-S2-F15-004-06 AC-S2-F15-007-02
  public ApiResponse<Batch> correctResidency(
      @Parameter(schema = @Schema(format = "uuid")) @PathVariable String resultId,
      @Parameter(hidden = true) HttpServletRequest request) {
    return response(
        residency.correctStream(request::getInputStream, body -> parseResidency(resultId, body)));
  }

  private static ApiResponse<Batch> response(ManageMonthResultReopenResourceHandler.Reopened done) {
    return ApiResponse.ok(
        new Batch(
            done.id(),
            done.revision(),
            done.ready(),
            done.cases().stream()
                .map(c ->
                    new Case(
                        c.studentAccountId(), c.complete(), List.of(), c.totalVnd(), c.reasons()))
                .toList()));
  }

  private ManageMonthResultReopenResourceHandler.Reopen parse(String resultId, String body) {
    if (!resultId.matches(UUID_TEXT)) throw invalid("resultId");
    try {
      JsonNode node = json.readValue(body);
      if (node == null
          || !node.isObject()
          || !new HashSet<>(node.propertyNames())
              .equals(
                  Set.of("expectedRevision", "sourceCorrectionReference", "reason", "requestId")))
        throw invalid("body");
      var revision = text(node, "expectedRevision");
      if (!revision.matches("[1-9][0-9]{0,17}")) throw invalid("expectedRevision");
      var reason = text(node, "reason");
      if (reason.isBlank() || reason.codePointCount(0, reason.length()) > 1000)
        throw invalid("reason");
      return new ManageMonthResultReopenResourceHandler.Reopen(
          UUID.fromString(resultId),
          FinanceRequestValues.uuid(text(node, "requestId"), "requestId"),
          Long.parseLong(revision),
          FinanceRequestValues.uuid(
              text(node, "sourceCorrectionReference"), "sourceCorrectionReference"),
          reason);
    } catch (JacksonException | NumberFormatException malformed) {
      throw invalid("body");
    }
  }

  private ManageResidencyCorrectionResourceHandler.Correct parseResidency(
      String resultId, String body) {
    if (!resultId.matches(UUID_TEXT)) throw invalid("resultId");
    try {
      JsonNode node = json.readValue(body);
      if (node == null
          || !node.isObject()
          || !new HashSet<>(node.propertyNames())
              .equals(
                  Set.of(
                      "expectedRevision",
                      "sourceCorrectionId",
                      "evidenceReference",
                      "reason",
                      "requestId"))) throw invalid("body");
      var revision = text(node, "expectedRevision");
      if (!revision.matches("[1-9][0-9]{0,17}")) throw invalid("expectedRevision");
      var reason = text(node, "reason");
      if (reason.isBlank() || reason.codePointCount(0, reason.length()) > 1000)
        throw invalid("reason");
      return new ManageResidencyCorrectionResourceHandler.Correct(
          UUID.fromString(resultId),
          FinanceRequestValues.uuid(text(node, "requestId"), "requestId"),
          FinanceRequestValues.uuid(text(node, "sourceCorrectionId"), "sourceCorrectionId"),
          Long.parseLong(revision),
          FinanceRequestValues.uuid(text(node, "evidenceReference"), "evidenceReference"),
          reason);
    } catch (JacksonException | NumberFormatException malformed) {
      throw invalid("body");
    }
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
