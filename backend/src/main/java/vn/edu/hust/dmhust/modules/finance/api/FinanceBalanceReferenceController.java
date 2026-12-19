package vn.edu.hust.dmhust.modules.finance.api;

import io.swagger.v3.oas.annotations.*;
import io.swagger.v3.oas.annotations.media.*;
import jakarta.servlet.http.HttpServletRequest;
import java.time.*;
import java.util.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.*;
import vn.edu.hust.dmhust.modules.finance.application.billing.ManageFinancialReferenceHandler;
import vn.edu.hust.dmhust.platform.error.*;
import vn.edu.hust.dmhust.platform.web.ApiResponse;

@RestController
@RequestMapping("/api/finance/balance-references")
@ConditionalOnProperty(name = "dms.finance.reference-api.enabled", havingValue = "true")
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
public class FinanceBalanceReferenceController {
  @Schema(
      name = "FinanceFinancialReferenceCreate",
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record CreateInput(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, format = "uuid") UUID requestId,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, format = "date-time") String asOf) {}

  @Schema(name = "FinanceFinancialReference")
  public record Reference(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID referenceId,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant asOf,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, pattern = "^(?:0|[1-9][0-9]*)$")
          String ledgerRevision) {}

  @Schema(name = "FinanceFinancialReferenceEnvelope")
  public record ReferenceEnvelope(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean success,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Reference data,
      @Schema(
              requiredMode = Schema.RequiredMode.REQUIRED,
              types = {"string", "null"})
          String message) {}

  private final ManageFinancialReferenceHandler commands;
  private final ObjectReader reader;

  public FinanceBalanceReferenceController(
      ManageFinancialReferenceHandler commands, ObjectMapper json) {
    this.commands = commands;
    reader =
        json.readerFor(JsonNode.class)
            .with(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
  }

  @Operation(
      operationId = "captureFinanceReference",
      summary = "Retain the actual committed cut for subsequent Finance reads")
  @io.swagger.v3.oas.annotations.parameters.RequestBody(
      required = true,
      content = @Content(schema = @Schema(implementation = CreateInput.class)))
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "409",
      description = "IDEMPOTENCY_CONFLICT")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "201",
      description = "Retained committed financial reference",
      content =
          @Content(
              mediaType = "application/json",
              schema = @Schema(implementation = ReferenceEnvelope.class)))
  @PostMapping(consumes = "application/json", produces = "application/json")
  @ResponseStatus(HttpStatus.CREATED)
  // TRACE: US-S2-F15-001
  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F15-008 AC-S2-F15-008-03
  public ApiResponse<Reference> create(HttpServletRequest request) {
    var result =
        commands.createStream(
            request::getInputStream,
            text -> {
              try {
                JsonNode n = reader.readValue(text);
                if (n == null
                    || !n.isObject()
                    || !new HashSet<>(n.propertyNames()).equals(Set.of("requestId", "asOf")))
                  throw invalid("body");
                var id = n.get("requestId");
                var time = n.get("asOf");
                if (id == null
                    || !id.isString()
                    || !id.asText()
                        .matches(
                            "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}"))
                  throw invalid("requestId");
                if (time == null || !time.isString()) throw invalid("asOf");
                var at = Instant.parse(time.asText());
                if (at.getNano() % 1000 != 0) throw invalid("asOf");
                return new ManageFinancialReferenceHandler.Create(UUID.fromString(id.asText()), at);
              } catch (JacksonException | DateTimeException malformed) {
                throw invalid("body");
              }
            });
    return ApiResponse.ok(
        new Reference(result.id(), result.asOf(), Long.toString(result.ledgerRevision())));
  }

  private static DomainException invalid(String field) {
    return DomainException.validation(
        List.of(new ValidationError(field, "INVALID", "Invalid " + field + ".")));
  }
}
