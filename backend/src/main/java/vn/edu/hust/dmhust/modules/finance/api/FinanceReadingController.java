package vn.edu.hust.dmhust.modules.finance.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.*;
import io.swagger.v3.oas.annotations.media.*;
import java.time.*;
import java.util.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;
import vn.edu.hust.dmhust.modules.finance.application.metering.ReadReadingDirectoryHandler;
import vn.edu.hust.dmhust.modules.finance.application.port.read.ReadingDirectoryReadRepository;
import vn.edu.hust.dmhust.platform.error.*;
import vn.edu.hust.dmhust.platform.web.ApiResponse;

@RestController
@RequestMapping("/api/finance/readings")
@ConditionalOnProperty(name = "dms.finance.reading-read-api.enabled", havingValue = "true")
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
public class FinanceReadingController {
  @Schema(name = "FinanceReadingRevision")
  @JsonInclude(JsonInclude.Include.ALWAYS)
  public record View(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, format = "uuid") UUID id,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, format = "uuid") UUID readingId,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, format = "uuid") UUID meterId,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, format = "date-time") Instant observedAt,
      @Schema(
              requiredMode = Schema.RequiredMode.REQUIRED,
              pattern = "^(?:0|[1-9][0-9]{0,11})(?:\\.[0-9]{1,6})?$")
          String registerValue,
      @Schema(
              requiredMode = Schema.RequiredMode.REQUIRED,
              allowableValues = {"kWh", "m3"})
          String unit,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String revision,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, format = "date-time") Instant recordedAt,
      @Schema(
              requiredMode = Schema.RequiredMode.REQUIRED,
              types = {"string", "null"})
          String supersedesRevision,
      @Schema(
              requiredMode = Schema.RequiredMode.REQUIRED,
              types = {"string", "null"},
              format = "uuid")
          UUID sourceCorrectionId,
      @Schema(
              requiredMode = Schema.RequiredMode.REQUIRED,
              types = {"string", "null"},
              maxLength = 1000)
          String reason) {
    static View from(ReadingDirectoryReadRepository.Revision r) {
      return new View(
          r.id(),
          r.readingId(),
          r.meterId(),
          r.observedAt(),
          r.value().stripTrailingZeros().toPlainString(),
          r.unit(),
          Long.toString(r.revision()),
          r.recordedAt(),
          r.supersedesRevision(),
          r.sourceCorrectionId(),
          r.reason());
    }
  }

  @Schema(name = "FinanceReadingPage")
  public record Page(
      @ArraySchema(
              arraySchema = @Schema(requiredMode = Schema.RequiredMode.REQUIRED),
              schema = @Schema(implementation = View.class))
          List<View> items,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int page,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int size,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long totalElements,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long totalPages) {
    public Page {
      items = List.copyOf(items);
    }
  }

  @Schema(name = "FinanceReadingHistory")
  public record History(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, format = "uuid") UUID readingId,
      @ArraySchema(
              arraySchema = @Schema(requiredMode = Schema.RequiredMode.REQUIRED),
              schema = @Schema(implementation = View.class))
          List<View> items,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int page,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int size,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long totalElements,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long totalPages) {
    public History {
      items = List.copyOf(items);
    }
  }

  @Schema(name = "FinanceReadingPageEnvelope")
  public record PageEnvelope(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean success,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Page data,
      @Schema(
              requiredMode = Schema.RequiredMode.REQUIRED,
              types = {"string", "null"})
          String message) {}

  @Schema(name = "FinanceReadingHistoryEnvelope")
  public record HistoryEnvelope(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean success,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) History data,
      @Schema(
              requiredMode = Schema.RequiredMode.REQUIRED,
              types = {"string", "null"})
          String message) {}

  private final ReadReadingDirectoryHandler reads;

  public FinanceReadingController(ReadReadingDirectoryHandler reads) {
    this.reads = reads;
  }

  @Operation(
      operationId = "listFinanceReadings",
      summary = "Read current accepted reading revisions")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Current reading page",
      content = @Content(schema = @Schema(implementation = PageEnvelope.class)))
  @GetMapping(produces = "application/json")
  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F15-002 AC-S2-F15-002-08
  public ApiResponse<Page> list(
      @Parameter(schema = @Schema(type = "integer", minimum = "0", defaultValue = "0"))
          @RequestParam(defaultValue = "0")
          String page,
      @Parameter(
              schema =
                  @Schema(type = "integer", minimum = "1", maximum = "100", defaultValue = "20"))
          @RequestParam(defaultValue = "20")
          String size,
      @Parameter(
              schema =
                  @Schema(
                      allowableValues = {"observedAt,desc", "observedAt,asc", "id,asc"},
                      defaultValue = "observedAt,desc"))
          @RequestParam(defaultValue = "observedAt,desc")
          String sort,
      @Parameter(schema = @Schema(format = "uuid")) @RequestParam(required = false) String meterId,
      @Parameter(
              schema =
                  @Schema(
                      format = "date-time",
                      description = "Inclusive filter boundary with explicit UTC offset"))
          @RequestParam(required = false)
          String from,
      @Parameter(
              schema =
                  @Schema(
                      format = "date-time",
                      description = "Exclusive filter boundary with explicit UTC offset"))
          @RequestParam(required = false)
          String to) {
    var p = reads.page(() -> query(page, size, sort, meterId, from, to));
    return ApiResponse.ok(
        new Page(
            p.items().stream().map(View::from).toList(),
            p.page(),
            p.size(),
            p.total(),
            pages(p.total(), p.size())));
  }

  @Operation(
      operationId = "readFinanceReadingHistory",
      summary = "Read immutable reading revisions and retained reasons")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Immutable revision page",
      content = @Content(schema = @Schema(implementation = HistoryEnvelope.class)))
  @GetMapping(value = "/{readingId}/history", produces = "application/json")
  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F15-002 AC-S2-F15-002-08
  public ApiResponse<History> history(
      @PathVariable String readingId,
      @Parameter(schema = @Schema(type = "integer", minimum = "0", defaultValue = "0"))
          @RequestParam(defaultValue = "0")
          String page,
      @Parameter(
              schema =
                  @Schema(type = "integer", minimum = "1", maximum = "100", defaultValue = "20"))
          @RequestParam(defaultValue = "20")
          String size) {
    var p =
        reads
            .history(() -> {
              int n = number(page, "page"), s = number(size, "size");
              if (s < 1 || s > 100) throw invalid("size");
              return new ReadReadingDirectoryHandler.HistoryQuery(
                  uuid(readingId, "readingId"), n, s);
            })
            .orElseThrow(DomainException::notFound);
    return ApiResponse.ok(
        new History(
            p.readingId(),
            p.items().stream().map(View::from).toList(),
            p.page(),
            p.size(),
            p.total(),
            pages(p.total(), p.size())));
  }

  private static ReadingDirectoryReadRepository.Query query(
      String page, String size, String sort, String meter, String from, String to) {
    try {
      return new ReadingDirectoryReadRepository.Query(
          meter == null ? null : uuid(meter, "meterId"),
          from == null ? null : OffsetDateTime.parse(from).toInstant(),
          to == null ? null : OffsetDateTime.parse(to).toInstant(),
          number(page, "page"),
          number(size, "size"),
          sort);
    } catch (IllegalArgumentException | DateTimeException invalid) {
      throw invalid("query");
    }
  }

  private static UUID uuid(String value, String field) {
    if (!value.matches(
        "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}"))
      throw invalid(field);
    return UUID.fromString(value);
  }

  private static int number(String value, String field) {
    try {
      if (!value.matches("[0-9]{1,10}")) throw new IllegalArgumentException();
      return Integer.parseInt(value);
    } catch (IllegalArgumentException invalid) {
      throw invalid(field);
    }
  }

  private static long pages(long total, int size) {
    return total / size + (total % size == 0 ? 0 : 1);
  }

  private static DomainException invalid(String field) {
    return DomainException.validation(
        List.of(new ValidationError(field, "INVALID", "Invalid " + field + ".")));
  }
}
