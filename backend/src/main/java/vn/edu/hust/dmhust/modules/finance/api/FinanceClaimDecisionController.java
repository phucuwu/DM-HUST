package vn.edu.hust.dmhust.modules.finance.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.finance.api.PaymentClaimController.ClaimResponse;
import vn.edu.hust.dmhust.modules.finance.application.payment.ManagePaymentClaimRejectionHandler;
import vn.edu.hust.dmhust.platform.web.ApiErrorResponse;
import vn.edu.hust.dmhust.platform.web.ApiResponse;

@RestController
public class FinanceClaimDecisionController {
  private final ManagePaymentClaimRejectionHandler decisions;

  public FinanceClaimDecisionController(ManagePaymentClaimRejectionHandler decisions) {
    this.decisions = decisions;
  }

  @Schema(
      name = "RejectPaymentClaim",
      requiredProperties = {"requestId", "reason"},
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record Reject(@NotNull UUID requestId, @NotBlank @Schema(minLength = 1) String reason) {}

  @JsonInclude(JsonInclude.Include.ALWAYS)
  @Schema(
      name = "FinancePaymentClaimDecision",
      requiredProperties = {"claim", "activePostingId", "receiptId"},
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record Decision(
      ClaimResponse claim,
      @Schema(
              types = {"string", "null"},
              format = "uuid")
          UUID activePostingId,
      @Schema(
              types = {"string", "null"},
              format = "uuid")
          UUID receiptId) {}

  @Schema(
      name = "FinancePaymentClaimDecisionEnvelope",
      requiredProperties = {"success", "data", "message"},
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record DecisionEnvelope(
      @Schema(allowableValues = {"true"}) boolean success,
      Decision data,
      @Schema(types = {"string", "null"}) String message) {}

  @Operation(
      operationId = "rejectClaim",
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
        description = "Rejected claim or original command result",
        content = @Content(schema = @Schema(implementation = DecisionEnvelope.class))),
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
        description = "Claim not found",
        content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "409",
        description = "Claim state or replay conflict",
        content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "500",
        description = "Unexpected server error",
        content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
  })
  // TRACE: US-S2-F16-004 AC-S2-F16-004-06 BR-S2-PAY-02 BR-AUTH-03 BR-AUTH-04
  // TRACE: US-S2-F16-004 AC-S2-F16-004-06 BR-S2-NOT-02
  @PostMapping(
      path = "/api/finance/payment-claims/{id}/reject",
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ApiResponse<Decision> rejectClaim(
      @PathVariable UUID id, @Valid @RequestBody Reject request) {
    var rejected = decisions.reject(request.requestId(), id, request.reason());
    return ApiResponse.ok(new Decision(ClaimResponse.from(rejected), null, null));
  }
}
