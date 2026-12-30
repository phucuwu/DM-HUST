package vn.edu.hust.dmhust.modules.finance.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.servlet.ServletException;
import java.io.IOException;
import java.math.BigInteger;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;
import vn.edu.hust.dmhust.modules.finance.application.payment.ManagePaymentClaimHandler;
import vn.edu.hust.dmhust.modules.finance.application.payment.PaymentClaimEvidenceValidator;
import vn.edu.hust.dmhust.modules.finance.application.payment.PaymentClaimEvidenceValidator.Rejected;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PaymentClaimWriteRepository.Claim;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PaymentClaimWriteRepository.Evidence;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PaymentClaimWriteRepository.Status;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PaymentClaimWriteRepository.Submission;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.web.ApiErrorResponse;
import vn.edu.hust.dmhust.platform.web.ApiResponse;

@RestController
public class PaymentClaimController {
  private static final Set<String> FIELDS =
      Set.of("requestId", "reportedDate", "reportedAmountVnd", "reportedReference", "priorClaimId");

  private final ManagePaymentClaimHandler claims;

  public PaymentClaimController(ManagePaymentClaimHandler claims) {
    this.claims = claims;
  }

  @Schema(
      name = "WithdrawPaymentClaim",
      requiredProperties = {"requestId"},
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record Command(UUID requestId) {}

  @Schema(
      name = "PaymentClaimResult",
      requiredProperties = {
        "id",
        "invoiceId",
        "priorClaimId",
        "status",
        "submittedAt",
        "reportedDate",
        "reportedAmountVnd",
        "reportedReference",
        "decisionAt",
        "permittedReason"
      },
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  @JsonInclude(JsonInclude.Include.ALWAYS)
  public record ClaimResponse(
      UUID id,
      UUID invoiceId,
      @Schema(
              types = {"string", "null"},
              format = "uuid")
          UUID priorClaimId,
      Status status,
      Instant submittedAt,
      LocalDate reportedDate,
      @Schema(pattern = "^[1-9][0-9]{0,27}$") String reportedAmountVnd,
      String reportedReference,
      @Schema(
              types = {"string", "null"},
              format = "date-time")
          Instant decisionAt,
      @Schema(types = {"string", "null"}) String permittedReason) {
    static ClaimResponse from(Claim claim) {
      return new ClaimResponse(
          claim.id(),
          claim.invoiceId(),
          claim.priorClaimId(),
          claim.status(),
          claim.submittedAt(),
          claim.reportedDate(),
          claim.reportedAmountVnd().toString(),
          claim.reportedReference(),
          claim.decisionAt(),
          claim.permittedReason());
    }
  }

  @Schema(
      name = "PaymentClaimEnvelope",
      requiredProperties = {"success", "data", "message"},
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record ClaimEnvelope(
      @Schema(allowableValues = {"true"}) boolean success,
      ClaimResponse data,
      @Schema(types = {"string", "null"}) String message) {}

  @Schema(
      name = "SubmitPaymentClaim",
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE,
      requiredProperties = {
        "requestId",
        "reportedDate",
        "reportedAmountVnd",
        "reportedReference",
        "evidence"
      })
  public record SubmitForm(
      UUID requestId,
      LocalDate reportedDate,
      @Schema(pattern = "^[1-9][0-9]{0,27}$") String reportedAmountVnd,
      @Schema(minLength = 1) String reportedReference,
      UUID priorClaimId,
      @Schema(type = "string", format = "binary") MultipartFile evidence) {}

  @Operation(
      operationId = "submitPaymentClaim",
      parameters =
          @Parameter(
              name = "X-XSRF-TOKEN",
              in = ParameterIn.HEADER,
              required = true,
              schema = @Schema(type = "string")),
      requestBody =
          @io.swagger.v3.oas.annotations.parameters.RequestBody(
              required = true,
              content =
                  @Content(
                      mediaType = MediaType.MULTIPART_FORM_DATA_VALUE,
                      schema = @Schema(implementation = SubmitForm.class))),
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "Claim result",
            content = @Content(schema = @Schema(implementation = ClaimEnvelope.class))),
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
            description = "Resource not found",
            content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "409",
            description = "Conflict",
            content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "413",
            description = "Evidence too large",
            content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "415",
            description = "Unsupported media type",
            content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "500",
            description = "Unexpected server error",
            content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
      })
  // TRACE: US-S2-F16-003 AC-S2-F16-003-01 AC-S2-F16-003-02 BR-S2-PAY-02
  // TRACE: US-S2-F16-003 AC-S2-F16-003-06 BR-S2-PAY-01 BR-S2-PAY-02
  @PostMapping(
      path = "/api/me/invoices/{id}/payment-claims",
      consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ApiResponse<ClaimResponse> submitPaymentClaim(
      @PathVariable UUID id,
      @Parameter(hidden = true) @RequestParam UUID requestId,
      @Parameter(hidden = true) @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate reportedDate,
      @Parameter(hidden = true) @RequestParam String reportedAmountVnd,
      @Parameter(hidden = true) @RequestParam String reportedReference,
      @Parameter(hidden = true) @RequestParam(required = false) UUID priorClaimId,
      @Parameter(hidden = true) @RequestParam("evidence") MultipartFile file,
      MultipartHttpServletRequest request)
      throws IOException, ServletException {
    if (request.getQueryString() != null
        || request.getParts().size() != (priorClaimId == null ? 5 : 6)
        || !FIELDS.containsAll(request.getParameterMap().keySet())
        || request.getParameterMap().values().stream().anyMatch(values -> values.length != 1)
        || !request.getMultiFileMap().keySet().equals(Set.of("evidence"))
        || request.getFiles("evidence").size() != 1
        || !reportedAmountVnd.matches("[1-9][0-9]{0,27}")
        || reportedReference.isBlank()
        || reportedReference.indexOf(0) >= 0) {
      throw DomainException.validation(List.of());
    }
    if (file.getSize() > PaymentClaimEvidenceValidator.MAX_BYTES)
      throw new Rejected(PaymentClaimEvidenceValidator.Reason.TOO_LARGE);
    var submission =
        new Submission(
            id, priorClaimId, reportedDate, new BigInteger(reportedAmountVnd), reportedReference);
    String type = file.getContentType();
    if (type != null) type = type.toLowerCase(Locale.ROOT);
    return ApiResponse.ok(
        ClaimResponse.from(
            claims.submit(requestId, submission, new Evidence(type, file.getBytes()))));
  }

  @Operation(
      operationId = "withdrawMyClaim",
      parameters =
          @Parameter(
              name = "X-XSRF-TOKEN",
              in = ParameterIn.HEADER,
              required = true,
              schema = @Schema(type = "string")),
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "Claim result",
            content = @Content(schema = @Schema(implementation = ClaimEnvelope.class))),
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
            description = "Resource not found",
            content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "409",
            description = "Conflict",
            content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "500",
            description = "Unexpected server error",
            content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
      })
  // TRACE: US-S2-F16-003 AC-S2-F16-003-05 BR-S2-PAY-02 BR-AUTH-03 BR-AUTH-04
  @PostMapping(
      path = "/api/me/payment-claims/{id}/withdraw",
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ApiResponse<ClaimResponse> withdrawMyClaim(
      @PathVariable UUID id, @RequestBody Command body) {
    if (body.requestId() == null) throw DomainException.validation(List.of());
    return ApiResponse.ok(ClaimResponse.from(claims.withdraw(body.requestId(), id)));
  }

  @Operation(
      operationId = "readMyClaimEvidence",
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "Private download",
            content = {
              @Content(
                  mediaType = "image/jpeg",
                  schema = @Schema(type = "string", format = "binary")),
              @Content(
                  mediaType = "image/png",
                  schema = @Schema(type = "string", format = "binary")),
              @Content(
                  mediaType = "application/pdf",
                  schema = @Schema(type = "string", format = "binary"))
            }),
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
            description = "Resource not found",
            content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "500",
            description = "Unexpected server error",
            content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
      })
  // TRACE: US-S2-F16-001 AC-S2-F16-001-04 BR-AUTH-03 BR-AUTH-04 BR-AUTH-195 BR-S2-NOT-02
  @GetMapping(
      path = "/api/me/payment-claims/{id}/evidence",
      produces = {"image/jpeg", "image/png", "application/pdf"})
  public ResponseEntity<byte[]> readMyClaimEvidence(@PathVariable UUID id) {
    var evidence = claims.evidence(id);
    String extension =
        switch (evidence.contentType()) {
          case "image/jpeg" -> "jpg";
          case "image/png" -> "png";
          case "application/pdf" -> "pdf";
          default -> throw new IllegalStateException("Unknown retained evidence type");
        };
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .header("X-Content-Type-Options", "nosniff")
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition.attachment()
                .filename("payment-claim." + extension)
                .build()
                .toString())
        .contentType(MediaType.parseMediaType(evidence.contentType()))
        .body(evidence.content());
  }

  @ExceptionHandler(Rejected.class)
  public ResponseEntity<ApiErrorResponse> rejected(Rejected failure) {
    int status =
        switch (failure.reason()) {
          case TOO_LARGE -> 413;
          case UNSUPPORTED_MEDIA -> 415;
          case INVALID_CONTENT -> 400;
        };
    return ResponseEntity.status(status)
        .contentType(MediaType.APPLICATION_JSON)
        .body(ApiErrorResponse.of(failure.reason().name(), "Evidence file could not be accepted."));
  }
}
