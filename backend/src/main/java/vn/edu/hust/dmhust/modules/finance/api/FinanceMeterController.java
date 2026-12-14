package vn.edu.hust.dmhust.modules.finance.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.servlet.http.HttpServletRequest;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.*;
import vn.edu.hust.dmhust.modules.finance.application.meter.ManageMeterCatalogHandler;
import vn.edu.hust.dmhust.modules.finance.application.meter.ReadMeterAssignmentHandler;
import vn.edu.hust.dmhust.modules.finance.application.meter.ReadMeterDirectoryHandler;
import vn.edu.hust.dmhust.modules.finance.domain.Meter;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ValidationError;
import vn.edu.hust.dmhust.platform.web.ApiResponse;

/** C's meter catalog HTTP candidate. Disabled until contract/schema rollout is coordinated. */
@RestController
@RequestMapping("/api/finance/meters")
@ConditionalOnProperty(name = "dms.finance.meter-read-api.enabled", havingValue = "true")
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
                  @Schema(implementation = vn.edu.hust.dmhust.platform.web.ApiErrorResponse.class)))
})
public class FinanceMeterController {
  @Schema(name = "FinanceMeter")
  @JsonInclude(JsonInclude.Include.ALWAYS)
  public record MeterResponse(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Meter.Utility utility,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String unit,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1, maxLength = 128)
          String identifier,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1, maxLength = 128)
          String revision,
      @Schema(
              requiredMode = Schema.RequiredMode.REQUIRED,
              types = {"string", "null"},
              pattern = "^(?=.*[1-9])(?:0|[1-9][0-9]{0,11})(?:\\.[0-9]{1,6})?$",
              description = "Positive configured limit; null means unknown/unconfigured.")
          String registerLimit) {
    static MeterResponse from(Meter meter, long revision) {
      if (revision < 0) throw new IllegalStateException("Invalid persisted meter revision");
      return new MeterResponse(
          meter.id(),
          meter.utility(),
          meter.unit(),
          meter.identifier(),
          Long.toString(revision),
          meter.registerLimit() == null
              ? null
              : meter.registerLimit().stripTrailingZeros().toPlainString());
    }
  }

  @Schema(name = "FinanceMeterPage")
  public record MeterPageResponse(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<MeterResponse> items,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "0") int page,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "1", maximum = "100") int size,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "0") long totalElements,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "0") long totalPages) {
    public MeterPageResponse {
      items = List.copyOf(items);
    }
  }

  /** Explicit documentation types avoid the shared raw ApiResponse schema erasing data's type. */
  @Schema(name = "FinanceMeterEnvelope")
  public record MeterEnvelope(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean success,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) MeterResponse data,
      @Schema(
              requiredMode = Schema.RequiredMode.REQUIRED,
              types = {"string", "null"})
          String message) {}

  @Schema(name = "FinanceMeterPageEnvelope")
  public record MeterPageEnvelope(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean success,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) MeterPageResponse data,
      @Schema(
              requiredMode = Schema.RequiredMode.REQUIRED,
              types = {"string", "null"})
          String message) {}

  private final ReadMeterDirectoryHandler meters;
  private final ReadMeterAssignmentHandler assignments;
  private final ManageMeterCatalogHandler writes;
  private final ObjectReader json;

  public FinanceMeterController(
      ReadMeterDirectoryHandler meters,
      ManageMeterCatalogHandler writes,
      ObjectMapper mapper,
      ReadMeterAssignmentHandler assignments) {
    this.meters = meters;
    this.writes = writes;
    this.assignments = assignments;
    json =
        mapper
            .readerFor(JsonNode.class)
            .with(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
  }

  @Schema(name = "FinanceMeterAssignment")
  @JsonInclude(JsonInclude.Include.ALWAYS)
  public record AssignmentResponse(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID meterId,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID roomId,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, format = "date-time")
          Instant effectiveFrom,
      @Schema(
              requiredMode = Schema.RequiredMode.REQUIRED,
              types = {"string", "null"},
              format = "date-time")
          Instant effectiveTo,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1, maxLength = 128)
          String revision) {}

  @Schema(name = "FinanceMeterAssignmentPage")
  public record AssignmentPageResponse(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<AssignmentResponse> items,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "0") int page,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "1", maximum = "100") int size,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "0") long totalElements,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "0") long totalPages) {
    public AssignmentPageResponse {
      items = List.copyOf(items);
    }
  }

  @Schema(name = "FinanceMeterAssignmentPageEnvelope")
  public record AssignmentPageEnvelope(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean success,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) AssignmentPageResponse data,
      @Schema(
              requiredMode = Schema.RequiredMode.REQUIRED,
              types = {"string", "null"})
          String message) {}

  @Operation(
      operationId = "listFinanceMeterAssignments",
      summary = "Read a meter's effective assignments")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Authorized assignment page",
      content =
          @Content(
              mediaType = "application/json",
              schema = @Schema(implementation = AssignmentPageEnvelope.class)))
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "404",
      description = "NOT_FOUND",
      content =
          @Content(
              mediaType = "application/json",
              schema =
                  @Schema(implementation = vn.edu.hust.dmhust.platform.web.ApiErrorResponse.class)))
  @GetMapping(value = "/{meterId}/assignments", produces = "application/json")
  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F15-002 AC-S2-F15-002-01 AC-S2-F15-002-08
  public ApiResponse<AssignmentPageResponse> assignments(
      @PathVariable String meterId,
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
                      allowableValues = {"effectiveFrom,asc", "effectiveFrom,desc", "id,asc"},
                      defaultValue = "effectiveFrom,asc"))
          @RequestParam(defaultValue = "effectiveFrom,asc")
          String sort) {
    var result =
        assignments
            .forMeter(() -> {
              if (!Set.of("effectiveFrom,asc", "effectiveFrom,desc", "id,asc").contains(sort))
                throw invalid("sort");
              int p = number(page, "page"), s = number(size, "size");
              if (s < 1 || s > 100) throw invalid("size");
              if (!meterId.matches(
                  "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}"))
                throw invalid("meterId");
              return new ReadMeterAssignmentHandler.MeterQuery(
                  UUID.fromString(meterId), p, s, sort);
            })
            .orElseThrow(DomainException::notFound);
    var items =
        result.assignments().stream()
            .map(row -> {
              var r = row.revision();
              var a = r.assignment();
              return new AssignmentResponse(
                  row.id(), a.meterId(), a.roomId(), a.from(), a.to(), Long.toString(r.revision()));
            })
            .toList();
    return ApiResponse.ok(
        new AssignmentPageResponse(
            items,
            result.page(),
            result.size(),
            result.total(),
            result.total() / result.size() + (result.total() % result.size() == 0 ? 0 : 1)));
  }

  @Schema(name = "FinanceMeterCreate")
  public record MeterCreateRequest(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID requestId,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Meter.Utility utility,
      @Schema(
              requiredMode = Schema.RequiredMode.REQUIRED,
              allowableValues = {"kWh", "m3"})
          String unit,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1, maxLength = 128)
          String identifier,
      @Schema(
              types = {"string", "null"},
              pattern = "^(?=.*[1-9])(?:0|[1-9][0-9]{0,11})(?:\\.[0-9]{1,6})?$",
              description = "Positive configured limit; null means unknown/unconfigured.")
          String registerLimit) {}

  @Operation(
      operationId = "createFinanceMeter",
      summary = "Create a Finance meter with an original request identity")
  @io.swagger.v3.oas.annotations.parameters.RequestBody(
      required = true,
      content =
          @Content(
              mediaType = "application/json",
              schema = @Schema(implementation = MeterCreateRequest.class)))
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "201",
      description = "Created or original request replay",
      content =
          @Content(
              mediaType = "application/json",
              schema = @Schema(implementation = MeterEnvelope.class)))
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "409",
      description = "IDEMPOTENCY_CONFLICT or METER_IDENTITY_CONFLICT",
      content =
          @Content(
              mediaType = "application/json",
              schema =
                  @Schema(implementation = vn.edu.hust.dmhust.platform.web.ApiErrorResponse.class)))
  @PostMapping(consumes = "application/json", produces = "application/json")
  @ResponseStatus(HttpStatus.CREATED)
  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 AC-S2-F15-001-05 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F15-002 AC-S2-F15-002-01
  public ApiResponse<MeterResponse> create(@Parameter(hidden = true) HttpServletRequest request) {
    // Initial revision 0 is the original creation snapshot written/cached by the command.
    return ApiResponse.ok(
        MeterResponse.from(writes.createStream(request::getInputStream, this::parseCreate), 0));
  }

  private ManageMeterCatalogHandler.Create parseCreate(String body) {
    try {
      JsonNode node = json.readValue(body);
      var allowed = Set.of("requestId", "utility", "unit", "identifier", "registerLimit");
      if (node == null
          || !node.isObject()
          || node.properties().stream().anyMatch(e -> !allowed.contains(e.getKey())))
        throw invalid("body");
      var id = text(node, "requestId");
      if (!id.matches(
          "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}"))
        throw invalid("requestId");
      var limit = node.get("registerLimit");
      BigDecimal value = null;
      if (limit != null && !limit.isNull()) {
        if (!limit.isString()
            || !limit.asText().matches("(?:0|[1-9][0-9]{0,11})(?:\\.[0-9]{1,6})?"))
          throw invalid("registerLimit");
        value = new BigDecimal(limit.asText());
      }
      return new ManageMeterCatalogHandler.Create(
          UUID.fromString(id),
          Meter.Utility.valueOf(text(node, "utility")),
          text(node, "unit"),
          text(node, "identifier"),
          value);
    } catch (JacksonException malformed) {
      throw invalid("body");
    }
  }

  private static String text(JsonNode node, String field) {
    var value = node.get(field);
    if (value == null || !value.isString()) throw invalid(field);
    return value.asText();
  }

  // TRACE: US-S2-F15-001 US-S2-F15-002 AC-S2-F15-001-01 AC-S2-F15-001-03 AC-S2-F15-001-05
  // AC-S2-F15-002-01 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  @Operation(operationId = "listFinanceMeters", summary = "Read the Finance meter directory")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Authorized meter page",
      content =
          @Content(
              mediaType = "application/json",
              schema = @Schema(implementation = MeterPageEnvelope.class)))
  @GetMapping(produces = "application/json")
  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 AC-S2-F15-001-05 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F15-002 AC-S2-F15-002-01
  public ApiResponse<MeterPageResponse> list(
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
                      allowableValues = {"id,asc", "id,desc"},
                      defaultValue = "id,asc"))
          @RequestParam(defaultValue = "id,asc")
          String sort,
      @Parameter(schema = @Schema(allowableValues = {"ELECTRICITY", "WATER"}))
          @RequestParam(required = false)
          String utility) {
    var result = meters.read(() -> parse(page, size, sort, utility));
    var items =
        result.meters().stream()
            .map(m ->
                MeterResponse.from(
                    m,
                    Objects.requireNonNull(
                        result.revisions().get(m.id()), "Missing persisted meter revision")))
            .toList();
    return ApiResponse.ok(
        new MeterPageResponse(
            items,
            result.page(),
            result.size(),
            result.total(),
            result.total() / result.size() + (result.total() % result.size() == 0 ? 0 : 1)));
  }

  // TRACE: US-S2-F15-001 US-S2-F15-002 AC-S2-F15-001-01 AC-S2-F15-001-03 AC-S2-F15-001-05
  // AC-S2-F15-002-01 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  @Operation(operationId = "getFinanceMeter", summary = "Read one Finance meter")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Authorized meter",
      content =
          @Content(
              mediaType = "application/json",
              schema = @Schema(implementation = MeterEnvelope.class)))
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "404",
      description = "NOT_FOUND",
      content =
          @Content(
              mediaType = "application/json",
              schema =
                  @Schema(implementation = vn.edu.hust.dmhust.platform.web.ApiErrorResponse.class)))
  @GetMapping(value = "/{meterId}", produces = "application/json")
  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 AC-S2-F15-001-05 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F15-002 AC-S2-F15-002-01
  public ApiResponse<MeterResponse> find(
      @Parameter(schema = @Schema(type = "string", format = "uuid")) @PathVariable String meterId) {
    var result =
        meters
            .snapshot(() -> {
              try {
                if (!meterId.matches(
                    "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}"))
                  throw new IllegalArgumentException();
                return UUID.fromString(meterId);
              } catch (IllegalArgumentException invalid) {
                throw invalid("meterId");
              }
            })
            .orElseThrow(DomainException::notFound);
    return ApiResponse.ok(MeterResponse.from(result.meter(), result.revision()));
  }

  private static ReadMeterDirectoryHandler.Query parse(
      String page, String size, String sort, String utility) {
    int p = number(page, "page"), s = number(size, "size");
    if (s < 1 || s > 100) throw invalid("size");
    if (!Set.of("id,asc", "id,desc").contains(sort)) throw invalid("sort");
    Meter.Utility u = null;
    if (utility != null)
      try {
        u = Meter.Utility.valueOf(utility);
      } catch (IllegalArgumentException bad) {
        throw invalid("utility");
      }
    return new ReadMeterDirectoryHandler.Query(p, s, u, sort);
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
