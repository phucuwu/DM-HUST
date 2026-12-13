package vn.edu.hust.dmhust.modules.finance.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;
import vn.edu.hust.dmhust.modules.finance.application.meter.ReadMeterDirectoryHandler;
import vn.edu.hust.dmhust.modules.finance.domain.Meter;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ValidationError;
import vn.edu.hust.dmhust.platform.web.ApiResponse;

/** C's exact read-only HTTP candidate. Disabled until contract/schema rollout is coordinated. */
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
              pattern = "^(?:0|[1-9][0-9]{0,11})(?:\\.[0-9]{1,6})?$")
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

  public FinanceMeterController(ReadMeterDirectoryHandler meters) {
    this.meters = meters;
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
