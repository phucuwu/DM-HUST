package vn.edu.hust.dmhust.modules.finance.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.ObjectReader;
import vn.edu.hust.dmhust.modules.finance.application.payment.ManagePostingCorrectionHandler;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ValidationError;
import vn.edu.hust.dmhust.platform.web.ApiErrorResponse;
import vn.edu.hust.dmhust.platform.web.ApiResponse;

@RestController
public class FinancePostingCorrectionController {
  private static final Set<String> FIELDS = Set.of("requestId", "reason", "targetClaimId");
  private final ManagePostingCorrectionHandler corrections;
  private final ObjectReader reader;

  public FinancePostingCorrectionController(
      ManagePostingCorrectionHandler corrections, ObjectMapper json) {
    this.corrections = corrections;
    reader =
        json.readerFor(JsonNode.class)
            .with(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
  }

  @Schema(
      name = "Correct",
      requiredProperties = {"requestId", "reason"},
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record Correct(UUID requestId, @Schema(minLength = 1) String reason, UUID targetClaimId) {}

  @JsonInclude(JsonInclude.Include.ALWAYS)
  @Schema(
      name = "Correction",
      requiredProperties = {
        "originalPostingId",
        "reversalPostingId",
        "correctedPostingId",
        "exceptionId",
        "receiptId",
        "recordedAt"
      },
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record Correction(
      UUID originalPostingId,
      UUID reversalPostingId,
      @Schema(
              types = {"string", "null"},
              format = "uuid")
          UUID correctedPostingId,
      @Schema(
              types = {"string", "null"},
              format = "uuid")
          UUID exceptionId,
      UUID receiptId,
      Instant recordedAt) {}

  @Schema(
      name = "CorrectionResponse",
      requiredProperties = {"success", "data", "message"},
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record CorrectionResponse(
      @Schema(allowableValues = {"true"}) boolean success,
      Correction data,
      @Schema(types = {"string", "null"}) String message) {}

  @Operation(
      operationId = "correctPosting",
      requestBody =
          @io.swagger.v3.oas.annotations.parameters.RequestBody(
              required = true,
              content = @Content(schema = @Schema(implementation = Correct.class))),
      parameters =
          @Parameter(
              name = "X-XSRF-TOKEN",
              in = ParameterIn.HEADER,
              required = true,
              description = "Raw value of XSRF-TOKEN cookie",
              schema = @Schema(type = "string")))
  @ApiResponses({
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "200",
        description = "Complete result, including exact command replay",
        content = @Content(schema = @Schema(implementation = CorrectionResponse.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "400",
        description = "Invalid request",
        content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "401",
        description = "Authentication required",
        content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "403",
        description = "Access forbidden",
        content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "404",
        description = "Posting not found",
        content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "409",
        description = "Posting state or replay conflict",
        content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "500",
        description = "Unexpected server error",
        content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "503",
        description = "Authoritative Finance data unavailable",
        content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
  })
  // TRACE: US-S2-F16-005 AC-S2-F16-005-01 BR-S2-PAY-01 BR-AUTH-03 BR-AUTH-04
  // TRACE: US-S2-F16-005 AC-S2-F16-005-02 AC-S2-F16-005-03 BR-S2-PAY-01
  @PostMapping(
      path = "/api/finance/postings/{id}/correct",
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ApiResponse<Correction> correctPosting(
      @PathVariable UUID id, @Parameter(hidden = true) @RequestBody byte[] body) {
    var request = parse(body);
    var result =
        corrections.correct(id, request.requestId(), request.reason(), request.targetClaimId());
    return ApiResponse.ok(
        new Correction(
            result.originalPostingId(),
            result.reversalPostingId(),
            result.correctedPostingId(),
            result.exceptionId(),
            result.receiptId(),
            result.recordedAt()));
  }

  @ExceptionHandler({
    DataAccessResourceFailureException.class,
    TransientDataAccessException.class,
    CannotCreateTransactionException.class
  })
  public ResponseEntity<ApiErrorResponse> postingUnavailable() {
    return ResponseEntity.status(503)
        .cacheControl(CacheControl.noStore())
        .body(ApiErrorResponse.of("PAYMENT_POSTING_UNAVAILABLE", "Posting data is unavailable."));
  }

  private Correct parse(byte[] body) {
    JsonNode node;
    try {
      node = reader.readValue(body);
    } catch (JacksonException malformed) {
      throw invalid("body");
    }
    if (node == null || !node.isObject() || !FIELDS.containsAll(node.propertyNames()))
      throw invalid("body");
    var reason = node.get("reason");
    if (reason == null
        || !reason.isString()
        || reason.asText().isBlank()
        || reason.asText().indexOf(0) >= 0) throw invalid("reason");
    return new Correct(
        uuid(node, "requestId"),
        reason.asText(),
        node.has("targetClaimId") ? uuid(node, "targetClaimId") : null);
  }

  private static UUID uuid(JsonNode node, String field) {
    var value = node.get(field);
    if (value == null
        || !value.isString()
        || !value
            .asText()
            .matches("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}"))
      throw invalid(field);
    return UUID.fromString(value.asText());
  }

  private static DomainException invalid(String field) {
    return DomainException.validation(
        List.of(new ValidationError(field, "INVALID", "Invalid " + field + ".")));
  }
}
