package vn.edu.hust.dmhust.modules.finance.api;

import io.swagger.v3.oas.annotations.*;
import io.swagger.v3.oas.annotations.media.*;
import jakarta.servlet.http.HttpServletRequest;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import vn.edu.hust.dmhust.modules.finance.application.evidence.*;
import vn.edu.hust.dmhust.modules.finance.application.port.read.EvidenceRow;
import vn.edu.hust.dmhust.modules.finance.domain.FinanceEvidence;
import vn.edu.hust.dmhust.platform.error.*;
import vn.edu.hust.dmhust.platform.web.ApiResponse;

@RestController
@RequestMapping("/api/finance/evidence")
@ConditionalOnProperty(name = "dms.finance.evidence-api.enabled", havingValue = "true")
@io.swagger.v3.oas.annotations.responses.ApiResponses({
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "400",
      description = "VALIDATION_FAILED",
      content =
          @Content(
              mediaType = "application/json",
              schema =
                  @Schema(
                      implementation = vn.edu.hust.dmhust.platform.web.ApiErrorResponse.class))),
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "401",
      description = "AUTH_REQUIRED",
      content =
          @Content(
              mediaType = "application/json",
              schema =
                  @Schema(
                      implementation = vn.edu.hust.dmhust.platform.web.ApiErrorResponse.class))),
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "403",
      description = "FORBIDDEN or CSRF_INVALID",
      content =
          @Content(
              mediaType = "application/json",
              schema =
                  @Schema(
                      implementation = vn.edu.hust.dmhust.platform.web.ApiErrorResponse.class))),
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "404",
      description = "NOT_FOUND",
      content =
          @Content(
              mediaType = "application/json",
              schema =
                  @Schema(
                      implementation = vn.edu.hust.dmhust.platform.web.ApiErrorResponse.class))),
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "500",
      description = "INTERNAL_ERROR",
      content =
          @Content(
              mediaType = "application/json",
              schema =
                  @Schema(implementation = vn.edu.hust.dmhust.platform.web.ApiErrorResponse.class)))
})
public class FinanceEvidenceController {
  @Schema(name = "FinanceEvidenceMetadata")
  public record Metadata(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) FinanceEvidence.Kind kind,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, pattern = "^[0-9a-f]{64}$")
          String sha256,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "1", maximum = "5242880")
          int sizeBytes,
      @Schema(
              requiredMode = Schema.RequiredMode.REQUIRED,
              allowableValues = {"text/csv", "text/plain", "application/json"})
          String mediaType,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, format = "date-time") Instant createdAt,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID createdBy,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean retentionHeld) {
    static Metadata from(EvidenceRow row) {
      return new Metadata(
          row.id(),
          row.kind(),
          row.sha256(),
          row.sizeBytes(),
          row.mediaType(),
          row.createdAt(),
          row.actorId(),
          row.retentionHeld());
    }
  }

  @Schema(name = "FinanceEvidenceEnvelope")
  public record Envelope(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean success,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Metadata data,
      @Schema(
              requiredMode = Schema.RequiredMode.REQUIRED,
              types = {"string", "null"})
          String message) {}

  private final ReadFinanceEvidenceHandler reads;
  private final ManageEvidenceResourceHandler writes;

  public FinanceEvidenceController(
      ReadFinanceEvidenceHandler reads, ManageEvidenceResourceHandler writes) {
    this.reads = reads;
    this.writes = writes;
  }

  @Operation(
      operationId = "getFinanceEvidence",
      summary = "Read private verified Finance evidence metadata")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Verified private metadata",
      content =
          @Content(
              mediaType = "application/json",
              schema = @Schema(implementation = Envelope.class)))
  @GetMapping(value = "/{evidenceId}", produces = "application/json")
  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F15-002 AC-S2-F15-002-02 AC-S2-F15-002-07
  public ApiResponse<Metadata> metadata(@PathVariable String evidenceId) {
    var row =
        reads.metadata(() -> uuid(evidenceId, "evidenceId")).orElseThrow(DomainException::notFound);
    return ApiResponse.ok(Metadata.from(row));
  }

  @Operation(
      operationId = "downloadFinanceEvidence",
      summary = "Download verified private evidence bytes")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Verified byte stream",
      content =
          @Content(
              mediaType = "application/octet-stream",
              schema = @Schema(type = "string", format = "binary")),
      headers = {
        @io.swagger.v3.oas.annotations.headers.Header(
            name = "Content-Disposition",
            schema = @Schema(type = "string")),
        @io.swagger.v3.oas.annotations.headers.Header(
            name = "X-Content-Type-Options",
            schema = @Schema(type = "string", allowableValues = "nosniff"))
      })
  @GetMapping(value = "/{evidenceId}/content", produces = "application/octet-stream")
  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F15-002 AC-S2-F15-002-02 AC-S2-F15-002-07
  public ResponseEntity<byte[]> content(@PathVariable String evidenceId) {
    var value =
        reads
            .read(() -> uuid(evidenceId, "evidenceId"))
            .orElseThrow(DomainException::notFound)
            .value();
    return ResponseEntity.ok()
        .contentType(MediaType.APPLICATION_OCTET_STREAM)
        .contentLength(value.sizeBytes())
        .cacheControl(CacheControl.noStore())
        .header("X-Content-Type-Options", "nosniff")
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition.attachment()
                .filename("finance-evidence-" + value.id() + ".bin")
                .build()
                .toString())
        .body(value.content());
  }

  @Operation(
      operationId = "uploadFinanceEvidence",
      summary = "Store a bounded private UTF-8 artifact",
      parameters =
          @Parameter(
              name = "X-XSRF-TOKEN",
              in = io.swagger.v3.oas.annotations.enums.ParameterIn.HEADER,
              required = true,
              schema = @Schema(type = "string"),
              description =
                  "Matching XSRF-TOKEN cookie value; existing cookie session authentication is required."))
  @io.swagger.v3.oas.annotations.parameters.RequestBody(
      required = true,
      content = {
        @Content(mediaType = "text/csv", schema = @Schema(type = "string", format = "binary")),
        @Content(mediaType = "text/plain", schema = @Schema(type = "string", format = "binary")),
        @Content(
            mediaType = "application/json",
            schema = @Schema(type = "string", format = "binary"))
      })
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "201",
      description = "Created or original upload replay",
      content =
          @Content(
              mediaType = "application/json",
              schema = @Schema(implementation = Envelope.class)))
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "409",
      description = "IDEMPOTENCY_CONFLICT",
      content =
          @Content(
              mediaType = "application/json",
              schema =
                  @Schema(implementation = vn.edu.hust.dmhust.platform.web.ApiErrorResponse.class)))
  @PostMapping(
      consumes = {"text/csv", "text/plain", "application/json"},
      produces = "application/json")
  @ResponseStatus(HttpStatus.CREATED)
  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 AC-S2-F15-001-05 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F15-002 AC-S2-F15-002-02 AC-S2-F15-002-07
  public ApiResponse<Metadata> upload(
      @Parameter(
              required = true,
              schema =
                  @Schema(
                      allowableValues = {
                        "READING_SOURCE",
                        "REPLACEMENT",
                        "ROLLOVER",
                        "CORRECTION"
                      }))
          @RequestParam(required = false)
          String kind,
      @Parameter(required = true, schema = @Schema(type = "string", format = "uuid"))
          @RequestParam(required = false)
          String requestId,
      HttpServletRequest request) {
    var row =
        writes.store(() -> {
          try {
            var media = MediaType.parseMediaType(request.getContentType());
            if (media.getCharset() != null && !StandardCharsets.UTF_8.equals(media.getCharset()))
              throw invalid("contentType");
            var type = media.getType() + "/" + media.getSubtype();
            if (kind == null) throw invalid("kind");
            return new ManageEvidenceResourceHandler.Upload(
                uuid(requestId, "requestId"),
                FinanceEvidence.Kind.valueOf(kind),
                type,
                request.getInputStream(),
                request.getContentLengthLong());
          } catch (IOException failed) {
            throw new UncheckedIOException("Cannot read evidence upload", failed);
          }
        });
    return ApiResponse.ok(Metadata.from(row));
  }

  private static UUID uuid(String value, String field) {
    if (value == null
        || !value.matches(
            "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}"))
      throw invalid(field);
    return UUID.fromString(value);
  }

  private static DomainException invalid(String field) {
    return DomainException.validation(
        List.of(new ValidationError(field, "INVALID", "Invalid " + field + ".")));
  }
}
