package vn.edu.hust.dmhust.modules.finance.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.*;
import io.swagger.v3.oas.annotations.media.*;
import jakarta.servlet.http.HttpServletRequest;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.*;
import vn.edu.hust.dmhust.modules.finance.application.metering.ManageImportResourceHandler;
import vn.edu.hust.dmhust.modules.finance.application.metering.ReadMeteringHandler;
import vn.edu.hust.dmhust.modules.finance.domain.MeterReadingPolicy;
import vn.edu.hust.dmhust.modules.finance.domain.ReadingBatchPolicy.SourceRow;
import vn.edu.hust.dmhust.modules.finance.domain.ReadingImport;
import vn.edu.hust.dmhust.platform.error.*;
import vn.edu.hust.dmhust.platform.web.ApiResponse;

@RestController
@RequestMapping("/api/finance/meter-imports")
@ConditionalOnProperty(name = "dms.finance.import-read-api.enabled", havingValue = "true")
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
      description = "FORBIDDEN",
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
                  @Schema(implementation = vn.edu.hust.dmhust.platform.web.ApiErrorResponse.class)))
})
public class FinanceMeterImportController {
  @Schema(name = "FinanceImportRow")
  @JsonInclude(JsonInclude.Include.ALWAYS)
  public record Row(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "0") int row,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) ReadingImport.Status status,
      @Schema(
              requiredMode = Schema.RequiredMode.REQUIRED,
              types = {"string", "null"})
          String reason) {
    static Row from(ReadingImport.RowReport row) {
      return new Row(row.row(), row.status(), row.reason());
    }
  }

  @Schema(name = "FinanceImportSummary")
  public record Summary(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1, maxLength = 128)
          String revision,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean accepted,
      @jakarta.validation.constraints.NotNull
          @ArraySchema(maxItems = 100, schema = @Schema(implementation = Row.class))
          List<Row> rowResults,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "0", maximum = "50000")
          int totalRows,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "0") long validRows,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "0") long duplicateRows,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "0") long exceptionRows) {
    public Summary {
      rowResults = List.copyOf(rowResults);
    }
  }

  @Schema(name = "FinanceImportRowPage")
  public record Page(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<Row> items,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "0") int page,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "1", maximum = "100") int size,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "0") long totalElements,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "0") long totalPages) {
    public Page {
      items = List.copyOf(items);
    }
  }

  @Schema(name = "FinanceImportSummaryEnvelope")
  public record SummaryEnvelope(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean success,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Summary data,
      @Schema(
              requiredMode = Schema.RequiredMode.REQUIRED,
              types = {"string", "null"})
          String message) {}

  @Schema(name = "FinanceImportPageEnvelope")
  public record PageEnvelope(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean success,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Page data,
      @Schema(
              requiredMode = Schema.RequiredMode.REQUIRED,
              types = {"string", "null"})
          String message) {}

  private final ReadMeteringHandler reads;

  private final ManageImportResourceHandler writes;
  private final ObjectReader json;

  public FinanceMeterImportController(
      @Qualifier("financeImportReads") ReadMeteringHandler reads,
      ManageImportResourceHandler writes,
      ObjectMapper mapper) {
    this.reads = reads;
    this.writes = writes;
    json =
        mapper
            .readerFor(JsonNode.class)
            .with(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
  }

  @Operation(
      operationId = "getFinanceMeterImport",
      summary = "Read the whole-file diagnostic summary")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Stored diagnostic summary",
      content =
          @Content(
              mediaType = "application/json",
              schema = @Schema(implementation = SummaryEnvelope.class)))
  @GetMapping(value = "/{importId}", produces = "application/json")
  // TRACE: US-S2-F15-001
  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F15-002 AC-S2-F15-002-02 AC-S2-F15-002-07
  public ApiResponse<Summary> summary(@PathVariable String importId) {
    var found =
        reads
            .findImportRequest(() -> FinanceRequestValues.uuid(importId, "importId"))
            .orElseThrow(DomainException::notFound);
    return ApiResponse.ok(summaryOf(found));
  }

  private static Summary summaryOf(ReadingImport found) {
    var report = found.report();
    return new Summary(
        found.id(),
        Long.toString(found.revision()),
        found.outcome() == ReadingImport.Outcome.ACCEPTED,
        report.stream().limit(100).map(Row::from).toList(),
        report.size(),
        report.stream().filter(r -> r.status() == ReadingImport.Status.VALID).count(),
        report.stream().filter(r -> r.status() == ReadingImport.Status.DUPLICATE).count(),
        report.stream().filter(r -> r.status() == ReadingImport.Status.EXCEPTION).count());
  }

  @Operation(
      operationId = "listFinanceMeterImportRows",
      summary = "Read stored row diagnostics in source order")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Stored diagnostic page",
      content =
          @Content(
              mediaType = "application/json",
              schema = @Schema(implementation = PageEnvelope.class)))
  @GetMapping(value = "/{importId}/rows", produces = "application/json")
  // TRACE: US-S2-F15-001
  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F15-002 AC-S2-F15-002-02 AC-S2-F15-002-07
  public ApiResponse<Page> rows(
      @PathVariable String importId,
      @Parameter(
              schema =
                  @Schema(type = "integer", format = "int32", minimum = "0", defaultValue = "0"))
          @RequestParam(defaultValue = "0")
          String page,
      @Parameter(
              schema =
                  @Schema(type = "integer", minimum = "1", maximum = "100", defaultValue = "20"))
          @RequestParam(defaultValue = "20")
          String size) {
    var found =
        reads
            .readImportRows(() -> {
              int p = number(page, "page"), s = number(size, "size");
              if (s < 1 || s > 100) throw invalid("size");
              return new ReadMeteringHandler.ImportQuery(
                  FinanceRequestValues.uuid(importId, "importId"), p, s);
            })
            .orElseThrow(DomainException::notFound);
    return ApiResponse.ok(
        new Page(
            found.rows().stream().map(Row::from).toList(),
            found.page(),
            found.size(),
            found.total(),
            found.total() / found.size() + (found.total() % found.size() == 0 ? 0 : 1)));
  }

  @Schema(
      name = "FinanceImportAcceptInput",
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record AcceptInput(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, format = "uuid") UUID requestId,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1, maxLength = 128)
          String expectedRevision) {}

  @Operation(operationId = "postImport4", summary = "Accept the entire validated source atomically")
  @io.swagger.v3.oas.annotations.parameters.RequestBody(
      required = true,
      content = @Content(schema = @Schema(implementation = AcceptInput.class)))
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Accepted complete import",
      content =
          @Content(
              mediaType = "application/json",
              schema = @Schema(implementation = SummaryEnvelope.class)))
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "409",
      description = "REVISION_CONFLICT or IDEMPOTENCY_CONFLICT")
  @PostMapping(
      value = "/{importId}/accept",
      consumes = "application/json",
      produces = "application/json")
  // TRACE: US-S2-F15-001
  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F15-002 AC-S2-F15-002-02 AC-S2-F15-002-03 AC-S2-F15-002-07
  public ApiResponse<Summary> accept(@PathVariable String importId, HttpServletRequest request) {
    return ApiResponse.ok(
        summaryOf(
            writes.acceptStream(
                request::getInputStream,
                text -> {
                  try {
                    JsonNode body = json.readValue(text);
                    if (body == null
                        || !body.isObject()
                        || !new HashSet<>(body.propertyNames())
                            .equals(Set.of("requestId", "expectedRevision"))) throw invalid("body");
                    String revision = text(body, "expectedRevision");
                    if (!revision.matches("0|[1-9][0-9]{0,18}")) throw invalid("expectedRevision");
                    long number;
                    try {
                      number = Long.parseLong(revision);
                    } catch (NumberFormatException malformed) {
                      throw invalid("expectedRevision");
                    }
                    if (number == Long.MAX_VALUE) throw invalid("expectedRevision");
                    return new ManageImportResourceHandler.Accept(
                        FinanceRequestValues.uuid(text(body, "requestId"), "requestId"),
                        FinanceRequestValues.uuid(importId, "importId"),
                        number);
                  } catch (JacksonException malformed) {
                    throw invalid("body");
                  }
                })));
  }

  @Schema(name = "FinanceImportReadingInput")
  public record ReadingInput(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, format = "uuid") UUID meterId,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, format = "date-time") String observedAt,
      @Schema(
              requiredMode = Schema.RequiredMode.REQUIRED,
              pattern = "^(?:0|[1-9][0-9]{0,11})(?:\\.[0-9]{1,6})?$")
          String registerValue,
      @Schema(
              requiredMode = Schema.RequiredMode.REQUIRED,
              allowableValues = {"kWh", "m3"})
          String unit,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, format = "uuid")
          UUID evidenceReference) {}

  @Schema(name = "FinanceImportCreateInput")
  public record CreateInput(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, format = "uuid") UUID requestId,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, format = "uuid") UUID sourceReference,
      UUID parentImportId,
      @ArraySchema(minItems = 1, maxItems = 500) List<ReadingInput> rows) {
    public CreateInput {
      rows = rows == null ? null : List.copyOf(rows);
    }
  }

  @Operation(
      operationId = "createFinanceImport",
      summary = "Validate and retain the complete staged source")
  @io.swagger.v3.oas.annotations.parameters.RequestBody(
      required = true,
      content = @Content(schema = @Schema(implementation = CreateInput.class)))
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "201",
      description = "Stored diagnostic or original replay",
      content = @Content(schema = @Schema(implementation = SummaryEnvelope.class)))
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "409",
      description = "IDEMPOTENCY_CONFLICT")
  @PostMapping(consumes = "application/json", produces = "application/json")
  @ResponseStatus(HttpStatus.CREATED)
  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F15-002 AC-S2-F15-002-02 AC-S2-F15-002-07
  public ApiResponse<Summary> create(@Parameter(hidden = true) HttpServletRequest request) {
    return ApiResponse.ok(
        summaryOf(writes.stageStream(request::getInputStream, body -> parseCreate(body, null))));
  }

  @Operation(
      operationId = "resubmitFinanceImport",
      summary = "Retain a corrected complete source linked to its original import")
  @io.swagger.v3.oas.annotations.parameters.RequestBody(
      required = true,
      content = @Content(schema = @Schema(implementation = CreateInput.class)))
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "201",
      description = "Stored linked diagnostic or original replay",
      content = @Content(schema = @Schema(implementation = SummaryEnvelope.class)))
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "409",
      description = "IDEMPOTENCY_CONFLICT")
  @PostMapping(
      value = "/{importId}/resubmissions",
      consumes = "application/json",
      produces = "application/json")
  @ResponseStatus(HttpStatus.CREATED)
  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F15-002 AC-S2-F15-002-02 AC-S2-F15-002-07
  public ApiResponse<Summary> resubmit(
      @PathVariable String importId, @Parameter(hidden = true) HttpServletRequest request) {
    return ApiResponse.ok(
        summaryOf(
            writes.stageStream(
                request::getInputStream,
                body -> parseCreate(body, FinanceRequestValues.uuid(importId, "importId")))));
  }

  private ManageImportResourceHandler.Create parseCreate(String body, UUID pathParent) {
    try {
      var n = (JsonNode) json.readValue(body);
      var fields = Set.of("requestId", "sourceReference", "parentImportId", "rows");
      if (n == null
          || !n.isObject()
          || n.properties().stream().anyMatch(e -> !fields.contains(e.getKey())))
        throw invalid("body");
      UUID request = FinanceRequestValues.uuid(text(n, "requestId"), "requestId"),
          source = FinanceRequestValues.uuid(text(n, "sourceReference"), "sourceReference");
      var parentValue = n.get("parentImportId");
      UUID parent =
          parentValue == null || parentValue.isNull()
              ? null
              : FinanceRequestValues.uuid(text(n, "parentImportId"), "parentImportId");
      if (pathParent != null) {
        if (parent != null && !parent.equals(pathParent)) throw invalid("parentImportId");
        parent = pathParent;
      }
      List<SourceRow> rows = null;
      var values = n.get("rows");
      if (values != null) {
        if (!values.isArray() || values.isEmpty() || values.size() > 500) throw invalid("rows");
        rows = new ArrayList<>();
        for (var r : values) {
          if (!r.isObject()
              || !new HashSet<>(r.propertyNames())
                  .equals(
                      Set.of(
                          "meterId", "observedAt", "registerValue", "unit", "evidenceReference")))
            throw invalid("rows");
          String price = text(r, "registerValue"), unit = text(r, "unit");
          if (!price.matches("(?:0|[1-9][0-9]{0,11})(?:\\.[0-9]{1,6})?")
              || !Set.of("kWh", "m3").contains(unit)) throw invalid("rows");
          rows.add(
              new SourceRow(
                  new MeterReadingPolicy.Reading(
                      FinanceRequestValues.uuid(text(r, "meterId"), "meterId"),
                      Instant.parse(text(r, "observedAt")),
                      new BigDecimal(price),
                      unit),
                  FinanceRequestValues.uuid(text(r, "evidenceReference"), "evidenceReference")));
        }
      }
      return new ManageImportResourceHandler.Create(request, source, parent, rows);
    } catch (JacksonException | java.time.DateTimeException malformed) {
      throw invalid("body");
    }
  }

  private static String text(JsonNode node, String name) {
    var v = node.get(name);
    if (v == null || !v.isString()) throw invalid(name);
    return v.asText();
  }

  private static int number(String value, String field) {
    try {
      if (!value.matches("[0-9]{1,10}")) throw new IllegalArgumentException();
      return Integer.parseInt(value);
    } catch (IllegalArgumentException bad) {
      throw invalid(field);
    }
  }

  private static DomainException invalid(String field) {
    return DomainException.validation(
        List.of(new ValidationError(field, "INVALID", "Invalid " + field + ".")));
  }
}
