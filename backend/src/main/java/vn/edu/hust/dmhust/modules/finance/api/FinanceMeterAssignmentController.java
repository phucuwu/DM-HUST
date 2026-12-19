package vn.edu.hust.dmhust.modules.finance.api;

import io.swagger.v3.oas.annotations.*;
import io.swagger.v3.oas.annotations.media.*;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.*;
import java.util.function.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;
import tools.jackson.core.*;
import tools.jackson.databind.*;
import vn.edu.hust.dmhust.modules.finance.application.input.FinanceJsonBody;
import vn.edu.hust.dmhust.modules.finance.application.meter.*;
import vn.edu.hust.dmhust.platform.error.*;
import vn.edu.hust.dmhust.platform.web.ApiResponse;

@RestController
@ConditionalOnProperty(name = "dms.finance.assignment-api.enabled", havingValue = "true")
@RequestMapping("/api/finance/meters/{meterId}/assignments")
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
public final class FinanceMeterAssignmentController {
  @Schema(name = "FinanceAssignmentEnvelope")
  public record Envelope(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean success,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
          FinanceMeterController.AssignmentResponse data,
      @Schema(
              requiredMode = Schema.RequiredMode.REQUIRED,
              types = {"string", "null"})
          String message) {}

  @Schema(
      name = "FinanceAssignmentCreate",
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record Create(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID requestId,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID roomId,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant effectiveFrom,
      @Schema(
              requiredMode = Schema.RequiredMode.REQUIRED,
              types = {"string", "null"})
          Instant effectiveTo,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID evidenceReference,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String expectedRevision) {}

  private final BiFunction<
          FinanceJsonBody.Body,
          Function<String, ManageMeterAssignmentResourceHandler.Draft>,
          ManageMeterAssignmentHandler.Outcome>
      assign;
  private final ObjectReader json;
  private final vn.edu.hust.dmhust.modules.finance.application.meter
          .ReadOriginalMeterAssignmentHandler
      original;

  public FinanceMeterAssignmentController(
      ManageMeterAssignmentResourceHandler handler,
      ObjectMapper mapper,
      vn.edu.hust.dmhust.modules.finance.application.meter.ReadOriginalMeterAssignmentHandler
          original) {
    this.original = original;
    assign = handler::assignDraftStream;
    json =
        mapper
            .readerFor(JsonNode.class)
            .with(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
  }

  @Operation(
      operationId = "assignFinanceMeter",
      summary = "Assign a meter to a room for an effective interval")
  @io.swagger.v3.oas.annotations.parameters.RequestBody(
      required = true,
      content = @Content(schema = @Schema(implementation = Create.class)))
  @PostMapping(consumes = "application/json", produces = "application/json")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Assignment or original request replay",
      content = @Content(schema = @Schema(implementation = Envelope.class)))
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "409",
      description = "METER_ASSIGNMENT_CONFLICT or IDEMPOTENCY_CONFLICT",
      content =
          @Content(
              schema =
                  @Schema(implementation = vn.edu.hust.dmhust.platform.web.ApiErrorResponse.class)))
  // TRACE: US-S2-F15-001 AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04
  // TRACE: US-S2-F15-002 AC-S2-F15-002-01
  public ApiResponse<FinanceMeterController.AssignmentResponse> create(
      @PathVariable String meterId, @Parameter(hidden = true) HttpServletRequest request) {
    var result = assign.apply(request::getInputStream, body -> parse(meterId, body));
    var a = result.assignment();
    return ApiResponse.ok(
        new FinanceMeterController.AssignmentResponse(
            result.assignmentId(),
            a.meterId(),
            a.roomId(),
            a.from(),
            a.to(),
            original.revision(result.assignmentId()).toString()));
  }

  private ManageMeterAssignmentResourceHandler.Draft parse(String meterId, String body) {
    try {
      JsonNode n = json.readValue(body);
      if (n == null
          || !n.isObject()
          || !new HashSet<>(n.propertyNames())
              .equals(
                  Set.of(
                      "requestId",
                      "roomId",
                      "effectiveFrom",
                      "effectiveTo",
                      "evidenceReference",
                      "expectedRevision"))) throw invalid("body");
      String revision = text(n, "expectedRevision");
      if (!revision.matches("0|[1-9][0-9]{0,18}")) throw invalid("expectedRevision");
      var from = Instant.parse(text(n, "effectiveFrom"));
      var end = n.get("effectiveTo");
      Instant to = end.isNull() ? null : Instant.parse(text(n, "effectiveTo"));
      if (from.getNano() % 1000 != 0
          || (to != null && (to.getNano() % 1000 != 0 || !to.isAfter(from))))
        throw invalid("effectiveTo");
      return new ManageMeterAssignmentResourceHandler.Draft(
          uuid(text(n, "requestId")),
          uuid(meterId),
          uuid(text(n, "roomId")),
          from,
          to,
          uuid(text(n, "evidenceReference")),
          revision);
    } catch (JacksonException | java.time.DateTimeException malformed) {
      throw invalid("body");
    }
  }

  private static UUID uuid(String value) {
    if (!value.matches(
        "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}"))
      throw invalid("id");
    return UUID.fromString(value);
  }

  private static String text(JsonNode n, String key) {
    var value = n.get(key);
    if (value == null || !value.isString()) throw invalid(key);
    return value.asText();
  }

  private static DomainException invalid(String field) {
    return DomainException.validation(
        List.of(new ValidationError(field, "INVALID", "Invalid " + field + ".")));
  }
}
