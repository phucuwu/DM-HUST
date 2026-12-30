package vn.edu.hust.dmhust.modules.finance.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.finance.application.payment.ReadPaymentClaimReviewHandler;
import vn.edu.hust.dmhust.modules.finance.application.port.read.PaymentClaimReviewReadRepository.QueueItem;
import vn.edu.hust.dmhust.modules.finance.application.port.read.PaymentClaimReviewReadRepository.Sort;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PaymentClaimWriteRepository.Status;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.web.ApiErrorResponse;
import vn.edu.hust.dmhust.platform.web.ApiResponse;
import vn.edu.hust.dmhust.platform.web.PageQuery;

@RestController
public class FinancePaymentClaimReviewController {
  private static final String CLAIMS = "/api/finance/payment-claims";
  private static final String DEFAULT_SORT = "submittedAt,desc";

  private final ReadPaymentClaimReviewHandler claims;

  public FinancePaymentClaimReviewController(ReadPaymentClaimReviewHandler claims) {
    this.claims = claims;
  }

  @JsonInclude(JsonInclude.Include.ALWAYS)
  @Schema(
      name = "FinancePaymentClaimQueueItem",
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
        "permittedReason",
        "studentAccountId"
      },
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record QueueItemResponse(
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
      @Schema(types = {"string", "null"}) String permittedReason,
      UUID studentAccountId) {
    static QueueItemResponse from(QueueItem row) {
      return new QueueItemResponse(
          row.id(),
          row.invoiceId(),
          row.priorClaimId(),
          Status.PENDING,
          row.submittedAt(),
          row.reportedDate(),
          row.reportedAmountVnd().toString(),
          row.reportedReference(),
          null,
          null,
          row.studentAccountId());
    }
  }

  @Schema(
      name = "FinancePaymentClaimQueuePage",
      requiredProperties = {"items", "page", "size", "totalElements", "totalPages"},
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record QueuePageResponse(
      List<QueueItemResponse> items,
      @Schema(minimum = "0") int page,
      @Schema(minimum = "1", maximum = "100") int size,
      @Schema(minimum = "0") long totalElements,
      @Schema(minimum = "0") int totalPages) {
    public QueuePageResponse {
      items = List.copyOf(items);
    }
  }

  @Schema(
      name = "FinancePaymentClaimQueueEnvelope",
      requiredProperties = {"success", "data", "message"},
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record QueueEnvelope(
      @Schema(allowableValues = {"true"}) boolean success,
      QueuePageResponse data,
      @Schema(types = {"string", "null"}) String message) {}

  @Operation(operationId = "listPendingClaims")
  @ApiResponses({
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "200",
        description = "Pending claim page",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = QueueEnvelope.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "400",
        description = "Invalid query",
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
        responseCode = "500",
        description = "Unexpected server error",
        content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
  })
  // TRACE: US-S2-F16-004 AC-S2-F16-004-05 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49 BR-S2-PAY-02
  @GetMapping(path = CLAIMS, produces = MediaType.APPLICATION_JSON_VALUE)
  public ApiResponse<QueuePageResponse> listPendingClaims(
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
                      defaultValue = DEFAULT_SORT,
                      allowableValues = {"submittedAt,asc", DEFAULT_SORT, "id,asc", "id,desc"}))
          @RequestParam(defaultValue = DEFAULT_SORT)
          String sort) {
    if (page < 0 || size < 1 || size > PageQuery.MAX_SIZE) {
      throw DomainException.validation(List.of());
    }
    Sort order =
        switch (sort) {
          case "submittedAt,asc" -> Sort.SUBMITTED_AT_ASC;
          case DEFAULT_SORT -> Sort.SUBMITTED_AT_DESC;
          case "id,asc" -> Sort.ID_ASC;
          case "id,desc" -> Sort.ID_DESC;
          default -> throw DomainException.validation(List.of());
        };
    var result = claims.pending(page, size, order);
    return ApiResponse.ok(
        new QueuePageResponse(
            result.items().stream().map(QueueItemResponse::from).toList(),
            result.page(),
            result.size(),
            result.totalElements(),
            result.totalPages()));
  }

  @Operation(operationId = "readSubmittedEvidence")
  @ApiResponses({
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "200",
        description = "Private download",
        content = {
          @Content(
              mediaType = MediaType.IMAGE_JPEG_VALUE,
              schema = @Schema(type = "string", format = "binary")),
          @Content(
              mediaType = MediaType.IMAGE_PNG_VALUE,
              schema = @Schema(type = "string", format = "binary")),
          @Content(
              mediaType = MediaType.APPLICATION_PDF_VALUE,
              schema = @Schema(type = "string", format = "binary"))
        },
        headers = {
          @Header(
              name = HttpHeaders.CACHE_CONTROL,
              schema = @Schema(allowableValues = {"no-store"})),
          @Header(name = HttpHeaders.CONTENT_DISPOSITION, schema = @Schema(type = "string")),
          @Header(name = "X-Content-Type-Options", schema = @Schema(allowableValues = {"nosniff"}))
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
  // TRACE: US-S2-F16-004 AC-S2-F16-004-05 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49 BR-S2-PAY-02
  @GetMapping(
      path = CLAIMS + "/{id}/evidence",
      produces = {
        MediaType.IMAGE_JPEG_VALUE,
        MediaType.IMAGE_PNG_VALUE,
        MediaType.APPLICATION_PDF_VALUE
      })
  public ResponseEntity<byte[]> readSubmittedEvidence(@PathVariable UUID id) {
    var evidence = claims.submittedEvidence(id);
    String extension =
        switch (evidence.contentType()) {
          case MediaType.IMAGE_JPEG_VALUE -> "jpg";
          case MediaType.IMAGE_PNG_VALUE -> "png";
          case MediaType.APPLICATION_PDF_VALUE -> "pdf";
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
}
