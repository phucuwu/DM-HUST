package vn.edu.hust.dmhust.modules.finance.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.*;
import io.swagger.v3.oas.annotations.media.*;
import jakarta.servlet.http.HttpServletRequest;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import tools.jackson.core.*;
import tools.jackson.databind.*;
import vn.edu.hust.dmhust.modules.finance.application.port.read.TariffReadRepository;
import vn.edu.hust.dmhust.modules.finance.application.tariff.ManageTariffResourceHandler;
import vn.edu.hust.dmhust.modules.finance.application.tariff.ReadTariffDirectoryHandler;
import vn.edu.hust.dmhust.modules.finance.domain.Meter;
import vn.edu.hust.dmhust.platform.error.*;
import vn.edu.hust.dmhust.platform.web.ApiResponse;

@RestController
@RequestMapping("/api/finance/utility-tariffs")
@ConditionalOnProperty(name = "dms.finance.tariff-read-api.enabled", havingValue = "true")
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
public class FinanceTariffController {
  @Schema(name = "FinanceTariff")
  @JsonInclude(JsonInclude.Include.ALWAYS)
  public record Tariff(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, format = "uuid") UUID id,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Meter.Utility utility,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, format = "uuid") UUID meterAssignmentId,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, format = "date")
          LocalDate effectiveMonth,
      @Schema(
              requiredMode = Schema.RequiredMode.REQUIRED,
              types = {"string", "null"},
              pattern = "^(?:0|[1-9][0-9]{0,11})(?:\\.[0-9]{1,6})?$")
          String unitPrice,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String revision,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean cancelled) {
    static Tariff from(TariffReadRepository.Entry v) {
      var r = v.rate();
      return new Tariff(
          v.id(),
          r.utility(),
          r.assignmentId(),
          r.effectiveMonth(),
          r.cancelled() ? null : r.price().stripTrailingZeros().toPlainString(),
          Long.toString(r.revision()),
          r.cancelled());
    }
  }

  @Schema(name = "FinanceTariffPage")
  public record Page(
      @ArraySchema(
              schema = @Schema(implementation = Tariff.class),
              arraySchema = @Schema(requiredMode = Schema.RequiredMode.REQUIRED))
          List<Tariff> items,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int page,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int size,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long totalElements,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long totalPages) {
    public Page {
      items = List.copyOf(items);
    }
  }

  @Schema(name = "FinanceTariffHistory")
  public record History(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, format = "uuid") UUID tariffId,
      @ArraySchema(
              schema = @Schema(implementation = Tariff.class),
              arraySchema = @Schema(requiredMode = Schema.RequiredMode.REQUIRED))
          List<Tariff> items,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int page,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int size,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long totalElements,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long totalPages) {
    public History {
      items = List.copyOf(items);
    }
  }

  @Schema(name = "FinanceTariffEnvelope")
  public record TariffEnvelope(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean success,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Tariff data,
      @Schema(
              requiredMode = Schema.RequiredMode.REQUIRED,
              types = {"string", "null"})
          String message) {}

  @Schema(name = "FinanceTariffPageEnvelope")
  public record PageEnvelope(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean success,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Page data,
      @Schema(
              requiredMode = Schema.RequiredMode.REQUIRED,
              types = {"string", "null"})
          String message) {}

  @Schema(name = "FinanceTariffHistoryEnvelope")
  public record HistoryEnvelope(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean success,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) History data,
      @Schema(
              requiredMode = Schema.RequiredMode.REQUIRED,
              types = {"string", "null"})
          String message) {}

  private final ReadTariffDirectoryHandler reads;

  private final ManageTariffResourceHandler writes;
  private final ObjectReader json;

  public FinanceTariffController(
      ReadTariffDirectoryHandler reads, ManageTariffResourceHandler writes, ObjectMapper mapper) {
    this.reads = reads;
    this.writes = writes;
    json =
        mapper
            .readerFor(JsonNode.class)
            .with(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
  }

  @Operation(operationId = "listFinanceTariffs", summary = "Read Finance utility tariff schedules")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Filtered current tariff page",
      content = @Content(schema = @Schema(implementation = PageEnvelope.class)))
  @GetMapping(produces = "application/json")
  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F15-003 AC-S2-F15-003-02
  public ApiResponse<Page> list(
      @Parameter(
              schema =
                  @Schema(type = "integer", format = "int32", minimum = "0", defaultValue = "0"))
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
                      allowableValues = {"effectiveMonth,desc", "effectiveMonth,asc", "id,asc"},
                      defaultValue = "effectiveMonth,desc"))
          @RequestParam(defaultValue = "effectiveMonth,desc")
          String sort,
      @Parameter(schema = @Schema(format = "uuid")) @RequestParam(required = false)
          String meterAssignmentId,
      @Parameter(schema = @Schema(allowableValues = {"ELECTRICITY", "WATER"}))
          @RequestParam(required = false)
          String utility) {
    var p = reads.read(() -> query(page, size, sort, meterAssignmentId, utility));
    return ApiResponse.ok(
        new Page(
            p.items().stream().map(Tariff::from).toList(),
            p.page(),
            p.size(),
            p.total(),
            pages(p.total(), p.size())));
  }

  @Operation(
      operationId = "readFinanceTariff",
      summary = "Read a current tariff with explicit cancellation state")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Current tariff",
      content = @Content(schema = @Schema(implementation = TariffEnvelope.class)))
  @GetMapping(value = "/{tariffId}", produces = "application/json")
  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F15-003 AC-S2-F15-003-02
  public ApiResponse<Tariff> find(@PathVariable String tariffId) {
    return ApiResponse.ok(
        Tariff.from(
            reads
                .find(() -> FinanceRequestValues.uuid(tariffId, "tariffId"))
                .orElseThrow(DomainException::notFound)));
  }

  @Operation(operationId = "readFinanceTariffHistory", summary = "Read immutable tariff revisions")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Tariff history page",
      content = @Content(schema = @Schema(implementation = HistoryEnvelope.class)))
  @GetMapping(value = "/{tariffId}/history", produces = "application/json")
  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F15-003 AC-S2-F15-003-02
  public ApiResponse<History> history(
      @PathVariable String tariffId,
      @Parameter(schema = @Schema(type = "integer", minimum = "0", defaultValue = "0"))
          @RequestParam(defaultValue = "0")
          String page,
      @Parameter(
              schema =
                  @Schema(type = "integer", minimum = "1", maximum = "100", defaultValue = "20"))
          @RequestParam(defaultValue = "20")
          String size) {
    var h =
        reads
            .history(() -> {
              int p = number(page, "page"), s = number(size, "size");
              if (s < 1 || s > 100) throw invalid("size");
              return new ReadTariffDirectoryHandler.HistoryQuery(
                  FinanceRequestValues.uuid(tariffId, "tariffId"), p, s);
            })
            .orElseThrow(DomainException::notFound);
    var p = h.page();
    var r = h.identity();
    var items =
        p.revisions().stream()
            .map(v -> {
              boolean cancelled = "CANCEL_FUTURE".equals(v.action());
              if (cancelled != (v.unitPrice() == null))
                throw new IllegalStateException("Invalid retained tariff price/state");
              return new Tariff(
                  p.tariffId(),
                  r.utility(),
                  r.assignmentId(),
                  v.effectiveMonth(),
                  cancelled ? null : v.unitPrice().stripTrailingZeros().toPlainString(),
                  Long.toString(v.revision()),
                  cancelled);
            })
            .toList();
    return ApiResponse.ok(
        new History(
            p.tariffId(), items, p.page(), p.size(), p.total(), pages(p.total(), p.size())));
  }

  private static TariffReadRepository.Query query(
      String page, String size, String sort, String assignment, String utility) {
    int p = number(page, "page"), s = number(size, "size");
    if (s < 1 || s > 100) throw invalid("size");
    if (!Set.of("effectiveMonth,desc", "effectiveMonth,asc", "id,asc").contains(sort))
      throw invalid("sort");
    Meter.Utility u = null;
    if (utility != null) {
      try {
        u = Meter.Utility.valueOf(utility);
      } catch (IllegalArgumentException bad) {
        throw invalid("utility");
      }
    }
    return new TariffReadRepository.Query(
        assignment == null ? null : FinanceRequestValues.uuid(assignment, "meterAssignmentId"),
        u,
        p,
        s,
        sort);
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

  @Schema(
      name = "FinanceTariffCreateInput",
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record CreateInput(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, format = "uuid") UUID requestId,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, format = "uuid") UUID meterAssignmentId,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1, maxLength = 128)
          String expectedRevision,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Meter.Utility utility,
      @Schema(
              requiredMode = Schema.RequiredMode.REQUIRED,
              format = "date",
              pattern = "(?!0000)[0-9]{4}-(?:0[1-9]|1[0-2])-01")
          LocalDate effectiveMonth,
      @Schema(
              requiredMode = Schema.RequiredMode.REQUIRED,
              pattern = "^(?:0|[1-9][0-9]{0,11})(?:\\.[0-9]{1,6})?$")
          String unitPrice) {}

  @Operation(
      operationId = "postTariff5",
      summary = "Schedule an assignment-scoped utility tariff",
      description =
          "UTF-8 JSON at most5MiB, preflight before IO, fresh locked Finance authorization after IO.")
  @io.swagger.v3.oas.annotations.parameters.RequestBody(
      required = true,
      content = @Content(schema = @Schema(implementation = CreateInput.class)))
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "201",
      description = "Initial tariff or original request replay",
      content = @Content(schema = @Schema(implementation = TariffEnvelope.class)))
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "409",
      description = "IDEMPOTENCY_CONFLICT, REVISION_CONFLICT or TARIFF_CONFLICT",
      content =
          @Content(
              schema =
                  @Schema(implementation = vn.edu.hust.dmhust.platform.web.ApiErrorResponse.class)))
  @PostMapping(consumes = "application/json", produces = "application/json")
  @ResponseStatus(HttpStatus.CREATED)
  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: AC-S2-F15-003-01 AC-S2-F15-003-02 AC-S2-F15-003-03 BR-RM-39 BR-RT-01 BR-RT-09
  public ApiResponse<Tariff> create(@Parameter(hidden = true) HttpServletRequest request) {
    var v = writes.createStream(request::getInputStream, this::parseCreate);
    return ApiResponse.ok(Tariff.from(new TariffReadRepository.Entry(v.tariffId(), v.rate())));
  }

  private ManageTariffResourceHandler.Create parseCreate(String body) {
    try {
      JsonNode node = json.readValue(body);
      if (node == null
          || !node.isObject()
          || !new HashSet<>(node.propertyNames())
              .equals(
                  Set.of(
                      "requestId",
                      "meterAssignmentId",
                      "expectedRevision",
                      "utility",
                      "effectiveMonth",
                      "unitPrice"))) throw invalid("body");
      String revision = text(node, "expectedRevision"), price = text(node, "unitPrice");
      if (revision.isBlank() || revision.codePointCount(0, revision.length()) > 128)
        throw invalid("expectedRevision");
      if (!price.matches("(?:0|[1-9][0-9]{0,11})(?:\\.[0-9]{1,6})?")) throw invalid("unitPrice");
      var date = text(node, "effectiveMonth");
      if (!date.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) throw invalid("effectiveMonth");
      var month = LocalDate.parse(date);
      if (month.getYear() < 1 || month.getDayOfMonth() != 1) throw invalid("effectiveMonth");
      return new ManageTariffResourceHandler.Create(
          FinanceRequestValues.uuid(text(node, "requestId"), "requestId"),
          FinanceRequestValues.uuid(text(node, "meterAssignmentId"), "meterAssignmentId"),
          revision,
          Meter.Utility.valueOf(text(node, "utility")),
          month,
          new BigDecimal(price));
    } catch (JacksonException | java.time.DateTimeException malformed) {
      throw invalid("body");
    }
  }

  private static String text(JsonNode node, String field) {
    var v = node.get(field);
    if (v == null || !v.isString()) throw invalid(field);
    return v.asText();
  }

  @Schema(
      name = "FinanceTariffAmendmentInput",
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record AmendmentInput(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, format = "uuid") UUID requestId,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1, maxLength = 128)
          String expectedRevision,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, format = "uuid") UUID sourceCorrectionId,
      @Schema(
              requiredMode = Schema.RequiredMode.REQUIRED,
              allowableValues = {"SUPERSEDE_FUTURE", "CANCEL_FUTURE", "CORRECT_EFFECTIVE"},
              description =
                  "CORRECT_EFFECTIVE is a reserved offered action and returns409; this candidate changes future unused tariffs only.")
          String action,
      @Schema(
              requiredMode = Schema.RequiredMode.REQUIRED,
              types = {"string", "null"},
              pattern = "^(?:0|[1-9][0-9]{0,11})(?:\\.[0-9]{1,6})?$")
          String unitPrice,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1, maxLength = 1000)
          String reason,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, format = "uuid")
          UUID evidenceReference) {}

  @Operation(
      operationId = "amendFinanceTariff",
      summary = "Amend or cancel a future unused tariff",
      description =
          "Bounded UTF-8 JSON with preflight before IO and fresh locked authorization before parsing. Historical correction remains unavailable and returns409 TARIFF_CONFLICT.")
  @io.swagger.v3.oas.annotations.parameters.RequestBody(
      required = true,
      content = @Content(schema = @Schema(implementation = AmendmentInput.class)))
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "201",
      description = "Retained future amendment or original request replay",
      content = @Content(schema = @Schema(implementation = TariffEnvelope.class)))
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "409",
      description = "IDEMPOTENCY_CONFLICT, REVISION_CONFLICT or TARIFF_CONFLICT",
      content =
          @Content(
              schema =
                  @Schema(implementation = vn.edu.hust.dmhust.platform.web.ApiErrorResponse.class)))
  @PostMapping(
      value = "/{tariffId}/amendments",
      consumes = "application/json",
      produces = "application/json")
  @ResponseStatus(HttpStatus.CREATED)
  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: AC-S2-F15-003-01 AC-S2-F15-003-02 AC-S2-F15-003-03 BR-RM-39 BR-RT-01 BR-RT-09
  public ApiResponse<Tariff> amend(
      @PathVariable String tariffId, @Parameter(hidden = true) HttpServletRequest request) {
    var value = writes.amendStream(request::getInputStream, body -> parseAmendment(tariffId, body));
    return ApiResponse.ok(
        Tariff.from(new TariffReadRepository.Entry(value.tariffId(), value.rate())));
  }

  private ManageTariffResourceHandler.Amendment parseAmendment(String tariffId, String body) {
    var id = FinanceRequestValues.uuid(tariffId, "tariffId");
    try {
      JsonNode node = json.readValue(body);
      if (node == null
          || !node.isObject()
          || !new HashSet<>(node.propertyNames())
              .equals(
                  Set.of(
                      "requestId",
                      "expectedRevision",
                      "sourceCorrectionId",
                      "action",
                      "unitPrice",
                      "reason",
                      "evidenceReference"))) throw invalid("body");
      var revision = text(node, "expectedRevision");
      if (!revision.matches("[1-9][0-9]{0,18}")) throw invalid("expectedRevision");
      long expected;
      try {
        expected = Long.parseLong(revision);
      } catch (NumberFormatException invalidRevision) {
        throw invalid("expectedRevision");
      }
      if (expected == Long.MAX_VALUE) throw invalid("expectedRevision");
      var action = text(node, "action");
      if (action.equals("CORRECT_EFFECTIVE"))
        throw DomainException.conflict(
            "TARIFF_CONFLICT",
            "Effective tariff correction requires an admitted source correction workflow.");
      if (!Set.of("SUPERSEDE_FUTURE", "CANCEL_FUTURE").contains(action)) throw invalid("action");
      boolean cancel = action.equals("CANCEL_FUTURE");
      var priceNode = node.get("unitPrice");
      if (priceNode == null || cancel != priceNode.isNull()) throw invalid("unitPrice");
      BigDecimal price = null;
      if (!cancel) {
        var priceText = text(node, "unitPrice");
        if (!priceText.matches("(?:0|[1-9][0-9]{0,11})(?:\\.[0-9]{1,6})?"))
          throw invalid("unitPrice");
        price = new BigDecimal(priceText);
      }
      var reason = text(node, "reason");
      if (reason.isBlank() || reason.codePointCount(0, reason.length()) > 1000)
        throw invalid("reason");
      return new ManageTariffResourceHandler.Amendment(
          FinanceRequestValues.uuid(text(node, "requestId"), "requestId"),
          id,
          expected,
          FinanceRequestValues.uuid(text(node, "sourceCorrectionId"), "sourceCorrectionId"),
          cancel,
          price,
          FinanceRequestValues.uuid(text(node, "evidenceReference"), "evidenceReference"),
          reason);
    } catch (JacksonException malformed) {
      throw invalid("body");
    }
  }
}
