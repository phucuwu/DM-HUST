package vn.edu.hust.dmhust.modules.finance.api;

import io.swagger.v3.oas.annotations.*;
import io.swagger.v3.oas.annotations.media.*;
import jakarta.servlet.http.HttpServletRequest;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import tools.jackson.core.*;
import tools.jackson.databind.*;
import vn.edu.hust.dmhust.modules.finance.application.metering.ManageReadingCorrectionResourceHandler;
import vn.edu.hust.dmhust.platform.error.*;
import vn.edu.hust.dmhust.platform.web.ApiResponse;

/**
 * Offered reading correction write (http-api.md, {@code FINANCE_READING_MANAGE}). Off unless {@code
 * dms.finance.reading-correction-api.enabled=true}, like every other Finance route.
 */
@RestController
@RequestMapping("/api/finance/readings")
@ConditionalOnProperty(name = "dms.finance.reading-correction-api.enabled", havingValue = "true")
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
      description =
          "IDEMPOTENCY_CONFLICT, REVISION_CONFLICT, CORRECTION_CONFLICT or CONCURRENT_RETRY",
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
public final class FinanceReadingCorrectionController {
  private static final String UUID_TEXT =
      "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}";
  private static final String VALUE = "^(?:0|[1-9][0-9]{0,11})(?:\\.[0-9]{1,6})?$";
  private static final Set<String> REQUIRED =
      Set.of(
          "requestId",
          "sourceCorrectionId",
          "expectedRevision",
          "registerValue",
          "observedAt",
          "unit",
          "evidenceReference",
          "reason");

  @Schema(
      name = "FinanceReadingCorrectionCreate",
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record Create(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, format = "uuid") UUID requestId,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, format = "uuid") UUID sourceCorrectionId,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1, maxLength = 128)
          String expectedRevision,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, pattern = VALUE) String registerValue,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, format = "date-time") String observedAt,
      @Schema(
              requiredMode = Schema.RequiredMode.REQUIRED,
              allowableValues = {"kWh", "m3"})
          String unit,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, format = "uuid") UUID evidenceReference,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1, maxLength = 1000)
          String reason,
      @Schema(
              requiredMode = Schema.RequiredMode.NOT_REQUIRED,
              types = {"string", "null"},
              format = "uuid",
              description =
                  "Optional retained ROLLOVER proof for the cycle the corrected observation closes"
                      + " (decision ROLL-1).")
          UUID rolloverEvidenceReference) {}

  @Schema(name = "FinanceReadingCorrectionEnvelope")
  public record Envelope(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean success,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) FinanceReadingController.View data,
      @Schema(
              requiredMode = Schema.RequiredMode.REQUIRED,
              types = {"string", "null"})
          String message) {}

  private final ManageReadingCorrectionResourceHandler corrections;
  private final ObjectReader json;

  public FinanceReadingCorrectionController(
      ManageReadingCorrectionResourceHandler corrections, ObjectMapper mapper) {
    this.corrections = corrections;
    json =
        mapper
            .readerFor(JsonNode.class)
            .with(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
  }

  @Operation(
      operationId = "correctFinanceReading",
      summary = "Correct an accepted reading and apply its financial effects atomically")
  @io.swagger.v3.oas.annotations.parameters.RequestBody(
      required = true,
      content = @Content(schema = @Schema(implementation = Create.class)))
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "201",
      description = "Corrected reading revision, or the original request replay",
      content = @Content(schema = @Schema(implementation = Envelope.class)))
  @PostMapping(
      value = "/{readingId}/corrections",
      consumes = "application/json",
      produces = "application/json")
  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 AC-S2-F15-002-06 BR-AUTH-03 BR-AUTH-04
  // TRACE: AC-S2-F15-002-08
  @ResponseStatus(HttpStatus.CREATED)
  public ApiResponse<FinanceReadingController.View> correct(
      @Parameter(schema = @Schema(format = "uuid")) @PathVariable String readingId,
      @Parameter(hidden = true) HttpServletRequest request) {
    return ApiResponse.ok(
        FinanceReadingController.View.from(
            corrections.correctStream(request::getInputStream, body -> parse(readingId, body))));
  }

  private ManageReadingCorrectionResourceHandler.Correct parse(String readingId, String body) {
    if (!readingId.matches(UUID_TEXT)) throw invalid("readingId");
    try {
      JsonNode node = json.readValue(body);
      if (node == null || !node.isObject()) throw invalid("body");
      var names = new HashSet<>(node.propertyNames());
      if (!names.containsAll(REQUIRED)) throw invalid("body");
      names.removeAll(REQUIRED);
      if (!names.isEmpty() && !names.equals(Set.of("rolloverEvidenceReference")))
        throw invalid("body");
      var revision = text(node, "expectedRevision");
      if (!revision.matches("[1-9][0-9]{0,17}")) throw invalid("expectedRevision");
      var value = text(node, "registerValue");
      if (!value.matches(VALUE)) throw invalid("registerValue");
      var observed = OffsetDateTime.parse(text(node, "observedAt")).toInstant();
      if (observed.getNano() % 1000 != 0) throw invalid("observedAt");
      var unit = text(node, "unit");
      if (!unit.equals("kWh") && !unit.equals("m3")) throw invalid("unit");
      var reason = text(node, "reason");
      if (reason.isBlank() || reason.codePointCount(0, reason.length()) > 1000)
        throw invalid("reason");
      UUID rollover = null;
      var rolloverNode = node.get("rolloverEvidenceReference");
      if (rolloverNode != null && !rolloverNode.isNull())
        rollover =
            FinanceRequestValues.uuid(
                text(node, "rolloverEvidenceReference"), "rolloverEvidenceReference");
      return new ManageReadingCorrectionResourceHandler.Correct(
          UUID.fromString(readingId),
          FinanceRequestValues.uuid(text(node, "requestId"), "requestId"),
          FinanceRequestValues.uuid(text(node, "sourceCorrectionId"), "sourceCorrectionId"),
          Long.parseLong(revision),
          new BigDecimal(value),
          observed,
          unit,
          FinanceRequestValues.uuid(text(node, "evidenceReference"), "evidenceReference"),
          reason,
          rollover);
    } catch (JacksonException | DateTimeException | NumberFormatException malformed) {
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
