package vn.edu.hust.dmhust.modules.finance.api;

import io.swagger.v3.oas.annotations.*;
import io.swagger.v3.oas.annotations.media.*;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.*;
import java.util.function.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import tools.jackson.core.*;
import tools.jackson.databind.*;
import vn.edu.hust.dmhust.modules.finance.application.input.FinanceJsonBody;
import vn.edu.hust.dmhust.modules.finance.application.meter.*;
import vn.edu.hust.dmhust.platform.error.*;
import vn.edu.hust.dmhust.platform.web.ApiResponse;

/** Candidate HTTP contract; activation waits for lead and consumer review of F15-REP-01. */
@RestController
@RequestMapping("/api/finance/meter-replacements")
@ConditionalOnProperty(name = "dms.finance.meter-replacement-api.enabled", havingValue = "true")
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
      responseCode = "500",
      description = "INTERNAL_ERROR",
      content =
          @Content(
              schema =
                  @Schema(implementation = vn.edu.hust.dmhust.platform.web.ApiErrorResponse.class)))
})
public final class FinanceMeterReplacementController {
  @Schema(
      name = "FinanceMeterReplacementCreate",
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record Create(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, format = "uuid") UUID requestId,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, format = "uuid") UUID assignmentId,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, format = "uuid") String expectedRevision,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, format = "uuid") UUID newMeterId,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, format = "date-time") Instant boundary,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, format = "uuid") UUID evidenceReference,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1, maxLength = 1000)
          String reason) {}

  @Schema(name = "FinanceMeterReplacement")
  public record Replacement(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID closedAssignmentId,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID openedAssignmentId,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID roomId,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID oldMeterId,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID newMeterId,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, format = "date-time") Instant boundary,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID oldFinalReadingId,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID newOpeningReadingId,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID evidenceReference) {
    static Replacement from(ManageMeterReplacementHandler.ReplacementOutcome value) {
      return new Replacement(
          value.closedAssignmentId(),
          value.openedAssignmentId(),
          value.openedAssignment().roomId(),
          value.closedAssignment().meterId(),
          value.openedAssignment().meterId(),
          value.openedAssignment().from(),
          value.oldFinalReadingId(),
          value.newOpeningReadingId(),
          value.evidenceReference());
    }
  }

  @Schema(name = "FinanceMeterReplacementEnvelope")
  public record Envelope(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean success,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Replacement data,
      @Schema(
              requiredMode = Schema.RequiredMode.REQUIRED,
              types = {"string", "null"})
          String message) {}

  private final BiFunction<
          FinanceJsonBody.Body,
          Function<String, ManageMeterReplacementResourceHandler.Replace>,
          ManageMeterReplacementHandler.ReplacementOutcome>
      replacements;
  private final ObjectReader json;

  public FinanceMeterReplacementController(
      ManageMeterReplacementResourceHandler replacements, ObjectMapper mapper) {
    this.replacements = replacements::replaceStream;
    json =
        mapper
            .readerFor(JsonNode.class)
            .with(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
  }

  @Operation(
      operationId = "replaceFinanceMeter",
      summary = "Replace an assigned room meter using retained boundary evidence")
  @io.swagger.v3.oas.annotations.parameters.RequestBody(
      required = true,
      content = @Content(schema = @Schema(implementation = Create.class)))
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "201",
      description = "Atomic replacement or original request replay",
      content = @Content(schema = @Schema(implementation = Envelope.class)))
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "409",
      description =
          "IDEMPOTENCY_CONFLICT, METER_ASSIGNMENT_CONFLICT, METER_SOURCE_CONFLICT or PROTECTED_CHARGE_BASIS",
      content =
          @Content(
              schema =
                  @Schema(implementation = vn.edu.hust.dmhust.platform.web.ApiErrorResponse.class)))
  @PostMapping(consumes = "application/json", produces = "application/json")
  @ResponseStatus(HttpStatus.CREATED)
  // TRACE: US-S2-F15-001 AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04
  // TRACE: US-S2-F15-002 AC-S2-F15-002-01 AC-S2-F15-002-06
  public ApiResponse<Replacement> create(@Parameter(hidden = true) HttpServletRequest request) {
    return ApiResponse.ok(
        Replacement.from(replacements.apply(request::getInputStream, this::parse)));
  }

  private ManageMeterReplacementResourceHandler.Replace parse(String body) {
    try {
      JsonNode node = json.readValue(body);
      if (node == null
          || !node.isObject()
          || !new HashSet<>(node.propertyNames())
              .equals(
                  Set.of(
                      "requestId",
                      "assignmentId",
                      "expectedRevision",
                      "newMeterId",
                      "boundary",
                      "evidenceReference",
                      "reason"))) throw invalid("body");
      String revision = text(node, "expectedRevision");
      if (!revision.matches(
          "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}"))
        throw invalid("expectedRevision");
      String reason = text(node, "reason");
      if (reason.isBlank() || reason.codePointCount(0, reason.length()) > 1000)
        throw invalid("reason");
      var boundary = Instant.parse(text(node, "boundary"));
      if (boundary.getNano() % 1000 != 0) throw invalid("boundary");
      return new ManageMeterReplacementResourceHandler.Replace(
          uuid(node, "requestId"),
          uuid(node, "assignmentId"),
          revision,
          uuid(node, "newMeterId"),
          boundary,
          uuid(node, "evidenceReference"),
          reason);
    } catch (JacksonException | java.time.DateTimeException malformed) {
      throw invalid("body");
    }
  }

  private static UUID uuid(JsonNode node, String field) {
    String value = text(node, field);
    if (!value.matches(
        "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}"))
      throw invalid(field);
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
