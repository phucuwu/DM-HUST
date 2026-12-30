package vn.edu.hust.dmhust.modules.finance.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import jakarta.servlet.ServletException;
import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;
import vn.edu.hust.dmhust.modules.finance.application.billing.ReadPaymentHistoryHandler.BalanceUnavailableException;
import vn.edu.hust.dmhust.modules.finance.application.payment.ManageReceivingQrHandler;
import vn.edu.hust.dmhust.modules.finance.application.payment.PaymentClaimEvidenceValidator;
import vn.edu.hust.dmhust.modules.finance.application.payment.PaymentClaimEvidenceValidator.Reason;
import vn.edu.hust.dmhust.modules.finance.application.payment.PaymentClaimEvidenceValidator.Rejected;
import vn.edu.hust.dmhust.modules.finance.application.payment.ReadTransferInstructionsHandler;
import vn.edu.hust.dmhust.modules.finance.application.payment.ReadTransferInstructionsHandler.Instructions;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.web.ApiErrorResponse;
import vn.edu.hust.dmhust.platform.web.ApiResponse;

@RestController
public class StaticTransferInstructionsController {
  private final ManageReceivingQrHandler changes;
  private final ReadTransferInstructionsHandler reads;

  public StaticTransferInstructionsController(
      ManageReceivingQrHandler changes, ReadTransferInstructionsHandler reads) {
    this.changes = changes;
    this.reads = reads;
  }

  @Schema(
      name = "ReceivingQrUpload",
      requiredProperties = {"requestId", "qr"},
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record UploadForm(
      UUID requestId, @Schema(type = "string", format = "binary") MultipartFile qr) {}

  @Schema(
      name = "ReceivingQrAttachment",
      requiredProperties = {"versionId", "associatedAt", "mediaType"},
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record Attachment(UUID versionId, Instant associatedAt, String mediaType) {}

  @Schema(
      name = "ReceivingQrAttachmentEnvelope",
      requiredProperties = {"success", "data", "message"},
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record AttachmentEnvelope(
      @Schema(allowableValues = {"true"}) boolean success,
      Attachment data,
      @Schema(types = {"string", "null"}) String message) {}

  @Schema(
      name = "StudentTransferInstructionFields",
      requiredProperties = {
        "bank",
        "beneficiary",
        "accountNumber",
        "invoiceReference",
        "suggestedVnd",
        "currency"
      },
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record TransferFields(
      String bank,
      String beneficiary,
      String accountNumber,
      String invoiceReference,
      @Schema(pattern = "^[1-9][0-9]{0,27}$") String suggestedVnd,
      @Schema(allowableValues = "VND") String currency) {}

  @Schema(
      name = "StudentTransferInstructions",
      oneOf = {Available.class, TextOnly.class, Unavailable.class})
  public sealed interface TransferInstructions permits Available, TextOnly, Unavailable {}

  @Schema(
      name = "StudentTransferInstructionsAvailable",
      requiredProperties = {"state", "fields", "qrPngBase64"},
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record Available(
      @Schema(allowableValues = "AVAILABLE") String state,
      TransferFields fields,
      @Schema(contentEncoding = "base64") String qrPngBase64)
      implements TransferInstructions {}

  @Schema(
      name = "StudentTransferInstructionsTextOnly",
      requiredProperties = {"state", "fields"},
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record TextOnly(@Schema(allowableValues = "TEXT_ONLY") String state, TransferFields fields)
      implements TransferInstructions {}

  @Schema(
      name = "StudentTransferInstructionsUnavailable",
      requiredProperties = {"state"},
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record Unavailable(
      @Schema(allowableValues = {"DESTINATION_UNAVAILABLE", "SETTLED"}) String state)
      implements TransferInstructions {}

  @Schema(
      name = "StudentTransferInstructionsEnvelope",
      requiredProperties = {"success", "data", "message"},
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record TransferEnvelope(
      @Schema(allowableValues = {"true"}) boolean success,
      TransferInstructions data,
      @Schema(types = {"string", "null"}) String message) {}

  @Operation(
      operationId = "attachReceivingQr",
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
                      schema = @Schema(implementation = UploadForm.class))))
  @ApiResponses({
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "200",
        description = "Associated QR or original command result",
        content = @Content(schema = @Schema(implementation = AttachmentEnvelope.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "400",
        description = "Invalid QR request or QR destination mismatch",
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
        description = "Instruction version not found",
        content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "409",
        description = "Association or replay conflict",
        content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "413",
        description = "QR file too large",
        content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "415",
        description = "Unsupported media",
        content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "500",
        description = "Unexpected server error",
        content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
  })
  // TRACE: US-S2-F16-002 AC-S2-F16-002-02 BR-S2-PAY-02
  @PutMapping(
      path = "/api/finance/receiving-instructions/{versionId}/qr",
      consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ApiResponse<Attachment> attachReceivingQr(
      @PathVariable UUID versionId,
      @Parameter(hidden = true) @RequestParam UUID requestId,
      @Parameter(hidden = true) @RequestParam("qr") MultipartFile qr,
      MultipartHttpServletRequest request)
      throws IOException, ServletException {
    if (request.getQueryString() != null
        || request.getParts().size() != 2
        || !request.getParameterMap().keySet().equals(Set.of("requestId"))
        || request.getParameterValues("requestId").length != 1
        || !request.getMultiFileMap().keySet().equals(Set.of("qr"))
        || request.getFiles("qr").size() != 1) {
      throw DomainException.validation(List.of());
    }
    if (qr.getSize() > PaymentClaimEvidenceValidator.MAX_BYTES) {
      throw new Rejected(Reason.TOO_LARGE);
    }
    String declaredType = qr.getContentType();
    String mediaType = declaredType == null ? "" : declaredType.toLowerCase(Locale.ROOT);
    if (!MediaType.IMAGE_PNG_VALUE.equals(mediaType)
        && !MediaType.IMAGE_JPEG_VALUE.equals(mediaType)) {
      throw new Rejected(Reason.UNSUPPORTED_MEDIA);
    }
    var saved = changes.attach(versionId, requestId, mediaType, qr.getBytes());
    return ApiResponse.ok(
        new Attachment(saved.versionId(), saved.associatedAt(), saved.mediaType()));
  }

  @ExceptionHandler(Rejected.class)
  public ResponseEntity<ApiErrorResponse> rejectedQr(Rejected failure) {
    int status =
        switch (failure.reason()) {
          case TOO_LARGE -> 413;
          case UNSUPPORTED_MEDIA -> 415;
          case INVALID_CONTENT -> 400;
        };
    return ResponseEntity.status(status)
        .contentType(MediaType.APPLICATION_JSON)
        .body(
            ApiErrorResponse.of(
                failure.reason().name(), "Receiving QR file could not be accepted."));
  }

  @ExceptionHandler(BalanceUnavailableException.class)
  public ResponseEntity<ApiErrorResponse> balanceUnavailable() {
    return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
        .cacheControl(CacheControl.noStore())
        .body(
            ApiErrorResponse.of("PAYMENT_BALANCE_UNAVAILABLE", "Invoice balance is unavailable."));
  }

  @Operation(operationId = "readMyInstructions")
  @ApiResponses({
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "200",
        description = "Current owned transfer instructions",
        headers =
            @Header(
                name = HttpHeaders.CACHE_CONTROL,
                schema = @Schema(type = "string", allowableValues = "no-store")),
        content = @Content(schema = @Schema(implementation = TransferEnvelope.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "400",
        description = "Invalid invoice reference",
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
        description = "Owned invoice not found",
        content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "500",
        description = "Unexpected server error",
        content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "503",
        description = "Authoritative balance unavailable",
        content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
  })
  // TRACE: US-S2-F16-002 AC-S2-F16-002-02 AC-S2-F16-002-03 BR-S2-PAY-02
  @GetMapping(
      path = "/api/me/invoices/{id}/transfer-instructions",
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<ApiResponse<TransferInstructions>> readMyInstructions(
      @PathVariable UUID id) {
    var instructions = reads.read(id);
    TransferInstructions response =
        switch (instructions.state()) {
          case AVAILABLE ->
              new Available(
                  instructions.state().name(), fields(instructions), instructions.qrPngBase64());
          case TEXT_ONLY -> new TextOnly(instructions.state().name(), fields(instructions));
          case DESTINATION_UNAVAILABLE, SETTLED -> new Unavailable(instructions.state().name());
        };
    return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ApiResponse.ok(response));
  }

  private static TransferFields fields(Instructions instructions) {
    var fields = instructions.fields();
    return new TransferFields(
        fields.bank(),
        fields.beneficiary(),
        fields.accountNumber(),
        fields.invoiceReference(),
        fields.suggestedVnd(),
        fields.currency());
  }
}
