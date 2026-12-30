package vn.edu.hust.dmhust.modules.finance.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;
import org.springframework.web.util.WebUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.ObjectReader;
import vn.edu.hust.dmhust.modules.finance.api.PaymentClaimController.ClaimResponse;
import vn.edu.hust.dmhust.modules.finance.application.payment.ManageReceiptHandler;
import vn.edu.hust.dmhust.modules.finance.application.payment.ManageReceiptHandler.Decision;
import vn.edu.hust.dmhust.modules.finance.application.payment.ManageReceiptHandler.ExceptionItem;
import vn.edu.hust.dmhust.modules.finance.application.payment.ManageReceiptHandler.ExistingProof;
import vn.edu.hust.dmhust.modules.finance.application.payment.ManageReceiptHandler.NewObservation;
import vn.edu.hust.dmhust.modules.finance.application.payment.ManageReceiptHandler.NewProof;
import vn.edu.hust.dmhust.modules.finance.application.payment.PaymentClaimEvidenceValidator.Reason;
import vn.edu.hust.dmhust.modules.finance.application.payment.PaymentClaimEvidenceValidator.Rejected;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.web.ApiErrorResponse;
import vn.edu.hust.dmhust.platform.web.ApiResponse;

@RestController
public class FinanceReceiptReviewController {
  private static final int MAX_PDF_BYTES = 5_000_000;
  private static final String CONFIRM = "/api/finance/payment-claims/{id}/confirm";
  private static final String EVIDENCE = "/api/finance/receipts/{id}/bank-evidence";
  private static final String EXCEPTIONS = "/api/finance/receipt-exceptions";
  private static final String DEFAULT_SORT = "openedAt,desc";
  private static final Set<String> CONFIRM_FIELDS =
      Set.of(
          "requestId",
          "exceptionId",
          "receivingAccountId",
          "canonicalBankId",
          "receivedDate",
          "receivedAt",
          "creditedCurrency",
          "creditedAmountVnd");
  private static final Set<String> CONFIRM_REQUIRED =
      Set.of(
          "requestId",
          "receivingAccountId",
          "canonicalBankId",
          "receivedDate",
          "creditedCurrency",
          "creditedAmountVnd");
  private static final Set<String> EXCEPTION_FIELDS =
      Set.of(
          "requestId",
          "kind",
          "reason",
          "claimId",
          "receivingAccountId",
          "receivedDate",
          "receivedAt",
          "canonicalBankId",
          "creditedCurrency",
          "creditedAmount");
  private static final Set<String> EXCEPTION_REQUIRED = Set.of("requestId", "kind", "reason");

  private final ManageReceiptHandler receipts;
  private final ObjectReader proofReader;

  public FinanceReceiptReviewController(ManageReceiptHandler receipts, ObjectMapper json) {
    this.receipts = receipts;
    proofReader =
        json.readerFor(ExistingProof.class)
            .with(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .with(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
  }

  @Schema(
      requiredProperties = {"requestId", "exceptionId"},
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record StoredProof(UUID requestId, UUID exceptionId) {}

  @Schema(
      requiredProperties = {
        "requestId",
        "receivingAccountId",
        "canonicalBankId",
        "receivedDate",
        "creditedCurrency",
        "creditedAmountVnd",
        "bankExtract"
      },
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record ConfirmForm(
      UUID requestId,
      UUID exceptionId,
      UUID receivingAccountId,
      @Schema(minLength = 1) String canonicalBankId,
      LocalDate receivedDate,
      Instant receivedAt,
      @Schema(allowableValues = "VND") String creditedCurrency,
      @Schema(pattern = "^[1-9][0-9]{0,27}$") String creditedAmountVnd,
      @Schema(type = "string", format = "binary") MultipartFile bankExtract) {}

  @Schema(
      requiredProperties = {"requestId", "kind", "reason", "bankExtract"},
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record ExceptionForm(
      UUID requestId,
      @Schema(
              allowableValues = {
                "UNCLAIMED",
                "AMBIGUOUS",
                "SPLIT",
                "UNVERIFIED_ID",
                "UNVERIFIED_AMOUNT"
              })
          String kind,
      @Schema(minLength = 1) String reason,
      UUID claimId,
      UUID receivingAccountId,
      LocalDate receivedDate,
      Instant receivedAt,
      @Schema(minLength = 1) String canonicalBankId,
      String creditedCurrency,
      @Schema(pattern = "^[0-9]+(\\.[0-9]+)?$") String creditedAmount,
      @Schema(type = "string", format = "binary") MultipartFile bankExtract) {}

  @JsonInclude(JsonInclude.Include.ALWAYS)
  @Schema(
      name = "FinanceReceiptDecision",
      requiredProperties = {"claim", "activePostingId", "receiptId"},
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record ReceiptDecision(
      ClaimResponse claim,
      @Schema(
              types = {"string", "null"},
              format = "uuid")
          UUID activePostingId,
      @Schema(
              types = {"string", "null"},
              format = "uuid")
          UUID receiptId) {
    static ReceiptDecision from(Decision result) {
      return new ReceiptDecision(
          ClaimResponse.from(result.claim()), result.activePostingId(), result.receiptId());
    }
  }

  @Schema(
      name = "FinanceReceiptDecisionEnvelope",
      requiredProperties = {"success", "data", "message"},
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record DecisionEnvelope(
      @Schema(allowableValues = "true") boolean success,
      ReceiptDecision data,
      @Schema(types = {"string", "null"}) String message) {}

  @JsonInclude(JsonInclude.Include.ALWAYS)
  @Schema(
      name = "FinanceReceiptException",
      requiredProperties = {"id", "openedAt", "kind", "receiptId", "reason", "claimId"},
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record ExceptionResponse(
      UUID id,
      Instant openedAt,
      @Schema(
              allowableValues = {
                "UNCLAIMED",
                "AMBIGUOUS",
                "SPLIT",
                "UNVERIFIED_ID",
                "UNVERIFIED_AMOUNT",
                "REVERSED"
              })
          String kind,
      @Schema(
              types = {"string", "null"},
              format = "uuid")
          UUID receiptId,
      @Schema(minLength = 1) String reason,
      @Schema(
              types = {"string", "null"},
              format = "uuid")
          UUID claimId) {
    static ExceptionResponse from(ExceptionItem result) {
      return new ExceptionResponse(
          result.id(),
          result.openedAt(),
          result.kind(),
          result.receiptId(),
          result.reason(),
          result.claimId());
    }
  }

  @Schema(
      name = "FinanceReceiptExceptionEnvelope",
      requiredProperties = {"success", "data", "message"},
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record ExceptionEnvelope(
      @Schema(allowableValues = "true") boolean success,
      ExceptionResponse data,
      @Schema(types = {"string", "null"}) String message) {}

  @Schema(
      name = "FinanceReceiptExceptionPage",
      requiredProperties = {"items", "page", "size", "totalElements", "totalPages"},
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record ExceptionPageResponse(
      List<ExceptionResponse> items,
      @Schema(minimum = "0") int page,
      @Schema(minimum = "1", maximum = "100") int size,
      @Schema(minimum = "0") long totalElements,
      @Schema(minimum = "0") int totalPages) {
    public ExceptionPageResponse {
      items = List.copyOf(items);
    }
  }

  @Schema(
      name = "FinanceReceiptExceptionPageEnvelope",
      requiredProperties = {"success", "data", "message"},
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record ExceptionPageEnvelope(
      @Schema(allowableValues = "true") boolean success,
      ExceptionPageResponse data,
      @Schema(types = {"string", "null"}) String message) {}

  @Operation(
      operationId = "confirmReceipt",
      parameters =
          @Parameter(
              name = "X-XSRF-TOKEN",
              in = ParameterIn.HEADER,
              required = true,
              schema = @Schema(type = "string")),
      requestBody =
          @io.swagger.v3.oas.annotations.parameters.RequestBody(
              required = true,
              content = {
                @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = StoredProof.class)),
                @Content(
                    mediaType = MediaType.MULTIPART_FORM_DATA_VALUE,
                    schema = @Schema(implementation = ConfirmForm.class))
              }))
  @ApiResponses({
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "200",
        description = "Claim decision and posting reference",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = DecisionEnvelope.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "400",
        description = "Invalid request",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = ApiErrorResponse.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "401",
        description = "Authentication required",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = ApiErrorResponse.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "403",
        description = "Access forbidden",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = ApiErrorResponse.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "404",
        description = "Resource not found",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = ApiErrorResponse.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "409",
        description = "Conflict",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = ApiErrorResponse.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "413",
        description = "Bank extract too large",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = ApiErrorResponse.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "415",
        description = "Unsupported media type",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = ApiErrorResponse.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "500",
        description = "Unexpected server error",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = ApiErrorResponse.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "503",
        description = "Authoritative Finance data unavailable",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = ApiErrorResponse.class)))
  })
  // TRACE: US-S2-F16-004 AC-S2-F16-004-01 BR-S2-PAY-01 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F16-004 AC-S2-F16-004-02 BR-S2-PAY-01 BR-S2-PAY-02
  // TRACE: US-S2-F16-004 AC-S2-F16-004-03 BR-S2-PAY-01
  // TRACE: US-S2-F16-004 AC-S2-F16-004-04 BR-S2-PAY-01 BR-S2-PAY-02
  @PostMapping(
      path = CONFIRM,
      consumes = {MediaType.APPLICATION_JSON_VALUE, MediaType.MULTIPART_FORM_DATA_VALUE},
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ApiResponse<ReceiptDecision> confirmReceipt(
      @PathVariable UUID id, HttpServletRequest request) throws IOException, ServletException {
    var multipart = WebUtils.getNativeRequest(request, MultipartHttpServletRequest.class);
    if (multipart != null) {
      var form = form(multipart, CONFIRM_FIELDS, CONFIRM_REQUIRED);
      var input = confirmInput(form.fields());
      byte[] extract = form.file().getBytes();
      return ApiResponse.ok(
          ReceiptDecision.from(
              PostingAvailability.require(() -> receipts.confirm(id, input, extract))));
    }
    ExistingProof existing;
    try {
      existing = proofReader.readValue(request.getInputStream());
    } catch (JacksonException invalid) {
      throw DomainException.validation(List.of());
    }
    if (existing == null || existing.requestId() == null || existing.exceptionId() == null) {
      throw DomainException.validation(List.of());
    }
    return ApiResponse.ok(
        ReceiptDecision.from(PostingAvailability.require(() -> receipts.confirm(id, existing))));
  }

  @Operation(operationId = "readBankExtract")
  @ApiResponses({
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "200",
        description = "Private bank extract",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_PDF_VALUE,
                schema = @Schema(type = "string", format = "binary")),
        headers = {
          @Header(name = HttpHeaders.CACHE_CONTROL, schema = @Schema(type = "string")),
          @Header(name = HttpHeaders.CONTENT_DISPOSITION, schema = @Schema(type = "string")),
          @Header(name = "X-Content-Type-Options", schema = @Schema(type = "string"))
        }),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "400",
        description = "Invalid request",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = ApiErrorResponse.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "401",
        description = "Authentication required",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = ApiErrorResponse.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "403",
        description = "Access forbidden",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = ApiErrorResponse.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "404",
        description = "Resource not found",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = ApiErrorResponse.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "500",
        description = "Unexpected server error",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = ApiErrorResponse.class)))
  })
  // TRACE: US-S2-F16-004 AC-S2-F16-004-01 BR-S2-PAY-01 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  @GetMapping(path = EVIDENCE, produces = MediaType.APPLICATION_PDF_VALUE)
  public ResponseEntity<byte[]> readBankExtract(@PathVariable UUID id) {
    return ResponseEntity.ok()
        .contentType(MediaType.APPLICATION_PDF)
        .cacheControl(CacheControl.noStore())
        .header("X-Content-Type-Options", "nosniff")
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition.attachment().filename("bank-extract.pdf").build().toString())
        .body(receipts.evidence(id));
  }

  @Operation(operationId = "listOpenExceptions")
  @ApiResponses({
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "200",
        description = "Open receipt exceptions",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = ExceptionPageEnvelope.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "400",
        description = "Invalid request",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = ApiErrorResponse.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "401",
        description = "Authentication required",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = ApiErrorResponse.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "403",
        description = "Access forbidden",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = ApiErrorResponse.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "500",
        description = "Unexpected server error",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = ApiErrorResponse.class)))
  })
  // TRACE: US-S2-F16-004 AC-S2-F16-004-02 BR-S2-PAY-01 BR-S2-PAY-02
  @GetMapping(path = EXCEPTIONS, produces = MediaType.APPLICATION_JSON_VALUE)
  public ApiResponse<ExceptionPageResponse> listOpenExceptions(
      @Parameter(schema = @Schema(type = "integer", minimum = "0", defaultValue = "0"))
          @RequestParam(defaultValue = "0")
          int page,
      @Parameter(
              schema =
                  @Schema(type = "integer", minimum = "1", maximum = "100", defaultValue = "20"))
          @RequestParam(defaultValue = "20")
          int size,
      @Parameter(
              schema =
                  @Schema(
                      type = "string",
                      defaultValue = DEFAULT_SORT,
                      allowableValues = {"openedAt,asc", DEFAULT_SORT, "id,asc", "id,desc"}))
          @RequestParam(defaultValue = DEFAULT_SORT)
          String sort) {
    if (page < 0
        || size < 1
        || size > 100
        || !Set.of("openedAt,asc", DEFAULT_SORT, "id,asc", "id,desc").contains(sort)) {
      throw DomainException.validation(List.of());
    }
    var result = receipts.exceptions(page, size, sort);
    return ApiResponse.ok(
        new ExceptionPageResponse(
            result.items().stream().map(ExceptionResponse::from).toList(),
            result.page(),
            result.size(),
            result.totalElements(),
            result.totalPages()));
  }

  @Operation(
      operationId = "registerReceiptException",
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
                      schema = @Schema(implementation = ExceptionForm.class))))
  @ApiResponses({
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "200",
        description = "Retained receipt exception",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = ExceptionEnvelope.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "400",
        description = "Invalid request",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = ApiErrorResponse.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "401",
        description = "Authentication required",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = ApiErrorResponse.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "403",
        description = "Access forbidden",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = ApiErrorResponse.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "404",
        description = "Resource not found",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = ApiErrorResponse.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "409",
        description = "Conflict",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = ApiErrorResponse.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "413",
        description = "Bank extract too large",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = ApiErrorResponse.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "415",
        description = "Unsupported media type",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = ApiErrorResponse.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "500",
        description = "Unexpected server error",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = ApiErrorResponse.class)))
  })
  // TRACE: US-S2-F16-004 AC-S2-F16-004-02 BR-S2-PAY-01 BR-S2-PAY-02
  @PostMapping(
      path = EXCEPTIONS,
      consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ApiResponse<ExceptionResponse> registerReceiptException(
      MultipartHttpServletRequest request) throws IOException, ServletException {
    var form = form(request, EXCEPTION_FIELDS, EXCEPTION_REQUIRED);
    var input = exceptionInput(form.fields());
    return ApiResponse.ok(ExceptionResponse.from(receipts.register(input, form.file().getBytes())));
  }

  @ExceptionHandler
  ResponseEntity<ApiErrorResponse> postingUnavailable(
      PostingAvailability.UnavailableException failure) {
    return failure.response();
  }

  @ExceptionHandler(Rejected.class)
  public ResponseEntity<ApiErrorResponse> invalidBankExtract(Rejected failure) {
    int status =
        switch (failure.reason()) {
          case TOO_LARGE -> 413;
          case UNSUPPORTED_MEDIA -> 415;
          case INVALID_CONTENT -> 400;
        };
    return ResponseEntity.status(status)
        .contentType(MediaType.APPLICATION_JSON)
        .body(ApiErrorResponse.of(failure.reason().name(), "Bank extract could not be accepted."));
  }

  private record BankForm(Map<String, String[]> fields, MultipartFile file) {
    String value(String name) {
      return valueOf(fields, name);
    }
  }

  private static BankForm form(
      MultipartHttpServletRequest request, Set<String> allowed, Set<String> required)
      throws IOException, ServletException {
    var parameters = request.getParameterMap();
    if (request.getQueryString() != null
        || !allowed.containsAll(parameters.keySet())
        || !parameters.keySet().containsAll(required)
        || parameters.values().stream().anyMatch(values -> values.length != 1)
        || request.getParts().size() != parameters.size() + 1
        || !request.getMultiFileMap().keySet().equals(Set.of("bankExtract"))
        || request.getFiles("bankExtract").size() != 1) {
      throw DomainException.validation(List.of());
    }
    var pdf = request.getFiles("bankExtract").getFirst();
    if (pdf.getSize() > MAX_PDF_BYTES) {
      throw new Rejected(Reason.TOO_LARGE);
    }
    if (!MediaType.APPLICATION_PDF_VALUE.equalsIgnoreCase(pdf.getContentType())) {
      throw new Rejected(Reason.UNSUPPORTED_MEDIA);
    }
    return new BankForm(parameters, pdf);
  }

  private static NewProof confirmInput(Map<String, String[]> fields) {
    try {
      return new NewProof(
          uuid(fields, "requestId"),
          uuid(fields, "exceptionId"),
          uuid(fields, "receivingAccountId"),
          valueOf(fields, "canonicalBankId"),
          date(fields, "receivedDate"),
          instant(fields, "receivedAt"),
          valueOf(fields, "creditedCurrency"),
          valueOf(fields, "creditedAmountVnd"));
    } catch (IllegalArgumentException | DateTimeParseException invalid) {
      throw DomainException.validation(List.of());
    }
  }

  private static NewObservation exceptionInput(Map<String, String[]> fields) {
    try {
      return new NewObservation(
          uuid(fields, "requestId"),
          valueOf(fields, "kind"),
          valueOf(fields, "reason"),
          uuid(fields, "claimId"),
          uuid(fields, "receivingAccountId"),
          date(fields, "receivedDate"),
          instant(fields, "receivedAt"),
          valueOf(fields, "canonicalBankId"),
          valueOf(fields, "creditedCurrency"),
          valueOf(fields, "creditedAmount"));
    } catch (IllegalArgumentException | DateTimeParseException invalid) {
      throw DomainException.validation(List.of());
    }
  }

  private static String valueOf(Map<String, String[]> fields, String name) {
    var values = fields.get(name);
    return values == null ? null : values[0];
  }

  private static UUID uuid(Map<String, String[]> fields, String name) {
    var value = valueOf(fields, name);
    return value == null ? null : UUID.fromString(value);
  }

  private static LocalDate date(Map<String, String[]> fields, String name) {
    var value = valueOf(fields, name);
    return value == null ? null : LocalDate.parse(value);
  }

  private static Instant instant(Map<String, String[]> fields, String name) {
    var value = valueOf(fields, name);
    return value == null ? null : Instant.parse(value);
  }
}
