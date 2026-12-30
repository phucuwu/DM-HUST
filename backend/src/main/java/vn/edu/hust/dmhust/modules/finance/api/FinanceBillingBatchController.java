package vn.edu.hust.dmhust.modules.finance.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.ObjectReader;
import vn.edu.hust.dmhust.modules.finance.application.billing.BillingBatchResult;
import vn.edu.hust.dmhust.modules.finance.application.billing.ManageBillingBatchHandler;
import vn.edu.hust.dmhust.modules.finance.application.billing.ReadBillingBatchHandler;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ValidationError;
import vn.edu.hust.dmhust.platform.web.ApiErrorResponse;
import vn.edu.hust.dmhust.platform.web.ApiResponse;

/**
 * Billing batches (contracts/http-api.md, billing-batch-read-prerequisites.md): prepare a selected
 * month from server facts, read the retained batch with its current results, and issue it whole.
 */
@RestController
@RequestMapping("/api/finance/billing-batches")
@ConditionalOnProperty(name = "dms.finance.billing-batch-api.enabled", havingValue = "true")
@io.swagger.v3.oas.annotations.responses.ApiResponses({
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "400",
      description = "VALIDATION_FAILED",
      content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "401",
      description = "AUTH_REQUIRED",
      content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "403",
      description = "FORBIDDEN or CSRF_INVALID",
      content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "404",
      description = "NOT_FOUND",
      content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "500",
      description = "INTERNAL_ERROR",
      content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
})
public class FinanceBillingBatchController {
  private static final String UUID_TEXT =
      "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}";
  private static final DateTimeFormatter DATE =
      DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT);

  public enum State {
    PREVIEW,
    NO_CHARGE,
    ISSUED
  }

  @Schema(
      name = "FinanceBillingBatchCreate",
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record Create(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) LocalDate billingMonth,
      @ArraySchema(
              schema = @Schema(format = "uuid"),
              minItems = 1,
              maxItems = 250,
              uniqueItems = true,
              arraySchema = @Schema(requiredMode = Schema.RequiredMode.REQUIRED))
          List<UUID> studentAccountIds,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID requestId) {
    public Create {
      studentAccountIds = List.copyOf(studentAccountIds);
    }
  }

  @Schema(
      name = "FinanceBillingBatchIssue",
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record Issue(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1, maxLength = 128)
          String expectedRevision,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) LocalDate dueDate,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID requestId) {}

  @Schema(name = "FinanceBillingExactRational")
  @JsonInclude(JsonInclude.Include.ALWAYS)
  public record Rational(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String numerator,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String denominator) {}

  @Schema(name = "FinanceBillingLineCalculation")
  @JsonInclude(JsonInclude.Include.ALWAYS)
  public record Calculation(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant periodStart,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant periodEnd,
      @Schema(
              requiredMode = Schema.RequiredMode.REQUIRED,
              allowableValues = {"resident-night", "kWh", "m3"})
          String unit,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String quantity,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String unitRateVnd,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int residentBillableNights,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int actualMonthDays,
      @Schema(
              requiredMode = Schema.RequiredMode.REQUIRED,
              types = {"integer", "null"})
          Integer roomBillableNights,
      @Schema(
              requiredMode = Schema.RequiredMode.REQUIRED,
              types = {"string", "null"})
          String roomConsumption,
      @Schema(
              requiredMode = Schema.RequiredMode.REQUIRED,
              types = {"string", "null"})
          String roundedRoomChargeVnd,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Rational exactAmountVnd,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String roundingAdjustmentVnd,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String roundingRuleVersion) {}

  @Schema(name = "FinanceBillingSourceReference")
  public record SourceReference(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String kind,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID resourceId,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String revision) {}

  @Schema(name = "FinanceBillingLine")
  public record Line(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID roomId,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID roomTypeId,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) LocalDate serviceMonth,
      @Schema(
              requiredMode = Schema.RequiredMode.REQUIRED,
              allowableValues = {"RENT", "ELECTRICITY", "WATER"})
          String kind,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, pattern = "^(?:0|[1-9][0-9]{0,27})$")
          String amountVnd,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1, maxLength = 128)
          String sourceRevision,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Calculation calculation,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<SourceReference> sourceReferences) {
    public Line {
      sourceReferences = List.copyOf(sourceReferences);
    }
  }

  @Schema(name = "FinanceBillingBatchCase")
  @JsonInclude(JsonInclude.Include.ALWAYS)
  public record Case(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID studentAccountId,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) State state,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean complete,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<Line> lines,
      @Schema(
              requiredMode = Schema.RequiredMode.REQUIRED,
              types = {"string", "null"},
              pattern = "^(?:0|[1-9][0-9]{0,27})$")
          String totalVnd,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<String> reasons) {
    public Case {
      lines = List.copyOf(lines);
      reasons = List.copyOf(reasons);
    }
  }

  @Schema(name = "FinanceBillingBatch")
  public record Batch(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) LocalDate billingMonth,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1, maxLength = 128)
          String revision,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant preparedAt,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean stale,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean ready,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<Case> cases) {
    public Batch {
      cases = List.copyOf(cases);
    }
  }

  @Schema(name = "FinanceBillingBatchIssueResult")
  public record IssueResult(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID batchId,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1, maxLength = 128)
          String revision,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<UUID> invoiceIds,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<UUID> noChargeResultIds) {
    public IssueResult {
      invoiceIds = List.copyOf(invoiceIds);
      noChargeResultIds = List.copyOf(noChargeResultIds);
    }
  }

  @Schema(name = "FinanceBillingBatchEnvelope")
  public record BatchEnvelope(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean success,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Batch data,
      @Schema(
              requiredMode = Schema.RequiredMode.REQUIRED,
              types = {"string", "null"})
          String message) {}

  @Schema(name = "FinanceBillingBatchIssueEnvelope")
  public record IssueEnvelope(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean success,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) IssueResult data,
      @Schema(
              requiredMode = Schema.RequiredMode.REQUIRED,
              types = {"string", "null"})
          String message) {}

  private final ManageBillingBatchHandler commands;
  private final ReadBillingBatchHandler reads;
  private final ObjectReader json;

  public FinanceBillingBatchController(
      ManageBillingBatchHandler commands, ReadBillingBatchHandler reads, ObjectMapper mapper) {
    this.commands = commands;
    this.reads = reads;
    json =
        mapper
            .readerFor(JsonNode.class)
            .with(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
  }

  @Operation(
      operationId = "prepareFinanceBillingBatch",
      summary = "Prepare a selected billing month from server facts")
  @io.swagger.v3.oas.annotations.parameters.RequestBody(
      required = true,
      content = @Content(schema = @Schema(implementation = Create.class)))
  @PostMapping(consumes = "application/json", produces = "application/json")
  @ResponseStatus(HttpStatus.CREATED)
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "201",
      description = "Prepared batch, or the original batch of a request replay",
      content = @Content(schema = @Schema(implementation = BatchEnvelope.class)))
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "409",
      description = "IDEMPOTENCY_CONFLICT or CONCURRENT_RETRY",
      content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
  // TRACE: US-S2-F15-001 AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F15-001 AC-S2-F15-001-05
  // TRACE: US-S2-F15-006 AC-S2-F15-006-01 AC-S2-F15-006-02 AC-S2-F15-006-05
  public ApiResponse<Batch> prepare(@Parameter(hidden = true) HttpServletRequest request) {
    return ApiResponse.ok(batch(commands.prepare(request::getInputStream, this::create)));
  }

  @Operation(
      operationId = "readFinanceBillingBatch",
      summary = "Read a prepared billing batch with its current results")
  @GetMapping(value = "/{batchId}", produces = "application/json")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Retained batch",
      content = @Content(schema = @Schema(implementation = BatchEnvelope.class)))
  // TRACE: US-S2-F15-001 AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F15-006 AC-S2-F15-006-02 AC-S2-F15-006-04
  public ApiResponse<Batch> read(
      @Parameter(schema = @Schema(format = "uuid")) @PathVariable String batchId) {
    return ApiResponse.ok(batch(reads.read(() -> uuid(batchId, "batchId"))));
  }

  @Operation(
      operationId = "issueFinanceBillingBatch",
      summary = "Issue every selected case of a prepared batch, or none")
  @io.swagger.v3.oas.annotations.parameters.RequestBody(
      required = true,
      content = @Content(schema = @Schema(implementation = Issue.class)))
  @PostMapping(
      value = "/{batchId}/issue",
      consumes = "application/json",
      produces = "application/json")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Issued batch, or the original outcome of a request replay",
      content = @Content(schema = @Schema(implementation = IssueEnvelope.class)))
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "409",
      description =
          "BILLING_BATCH_NOT_READY, REVISION_CONFLICT, IDEMPOTENCY_CONFLICT or CONCURRENT_RETRY",
      content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
  // TRACE: US-S2-F15-001 AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F15-001 AC-S2-F15-001-02 AC-S2-F15-001-05
  // TRACE: US-S2-F15-006 AC-S2-F15-006-01 AC-S2-F15-006-02 AC-S2-F15-006-04
  // TRACE: US-S2-F15-006 AC-S2-F15-006-03 BR-RT-03 BR-RM-55
  // TRACE: US-S2-F15-006 AC-S2-F15-006-05 AC-S2-F15-006-06 BR-S2-NOT-01
  public ApiResponse<IssueResult> issue(
      @Parameter(schema = @Schema(format = "uuid")) @PathVariable String batchId,
      @Parameter(hidden = true) HttpServletRequest request) {
    var result = commands.issue(request::getInputStream, body -> issueDraft(batchId, body));
    return ApiResponse.ok(
        new IssueResult(
            result.batchId(), result.revision(), result.invoiceIds(), result.noChargeResultIds()));
  }

  private ManageBillingBatchHandler.PrepareDraft create(String body) {
    var n = object(body, Set.of("billingMonth", "studentAccountIds", "requestId"));
    var ids = n.get("studentAccountIds");
    if (!ids.isArray() || ids.isEmpty() || ids.size() > 250) throw invalid("studentAccountIds");
    var students = new LinkedHashSet<UUID>();
    for (var id : ids) {
      if (!id.isString()) throw invalid("studentAccountIds");
      if (!students.add(uuid(id.stringValue(), "studentAccountIds")))
        throw invalid("studentAccountIds");
    }
    return new ManageBillingBatchHandler.PrepareDraft(
        uuid(text(n, "requestId"), "requestId"),
        date(text(n, "billingMonth"), "billingMonth"),
        students);
  }

  private ManageBillingBatchHandler.IssueDraft issueDraft(String batchId, String body) {
    var id = uuid(batchId, "batchId");
    var n = object(body, Set.of("expectedRevision", "dueDate", "requestId"));
    var revision = text(n, "expectedRevision");
    int length = revision.codePointCount(0, revision.length());
    if (revision.isBlank() || length > 128) throw invalid("expectedRevision");
    return new ManageBillingBatchHandler.IssueDraft(
        uuid(text(n, "requestId"), "requestId"), id, revision, date(text(n, "dueDate"), "dueDate"));
  }

  private JsonNode object(String body, Set<String> keys) {
    JsonNode n;
    try {
      n = json.readValue(body);
    } catch (JacksonException malformed) {
      throw invalid("body");
    }
    if (n == null || !n.isObject() || !new HashSet<>(n.propertyNames()).equals(keys))
      throw invalid("body");
    return n;
  }

  private static Batch batch(BillingBatchResult b) {
    return new Batch(
        b.id(),
        b.billingMonth(),
        b.revision(),
        b.preparedAt(),
        b.stale(),
        b.ready(),
        b.cases().stream()
            .map(c ->
                new Case(
                    c.studentAccountId(),
                    State.valueOf(c.state()),
                    c.complete(),
                    c.lines().stream().map(l -> line(l, c.currentRevisionId())).toList(),
                    c.total() == null ? null : c.total().toString(),
                    c.reasons()))
            .toList());
  }

  private static Line line(BillingBatchResult.Line line, UUID revision) {
    var l = line.original();
    var c = line.explanation().calculation();
    var unit =
        switch (c.unit()) {
          case RESIDENT_NIGHT -> "resident-night";
          case KWH -> "kWh";
          case M3 -> "m3";
        };
    return new Line(
        l.id(),
        l.roomId(),
        l.roomTypeId(),
        l.serviceMonth(),
        l.kind().name(),
        l.roundedAmount().toString(),
        revision.toString(),
        new Calculation(
            c.periodStart(),
            c.periodEnd(),
            unit,
            c.quantity().toPlainString(),
            c.unitRateVnd().toPlainString(),
            c.residentBillableNights(),
            c.actualMonthDays(),
            c.roomBillableNights(),
            c.roomConsumption() == null ? null : c.roomConsumption().toPlainString(),
            c.roundedRoomChargeVnd() == null ? null : c.roundedRoomChargeVnd().toString(),
            new Rational(
                c.exactAmountVnd().numerator().toString(),
                c.exactAmountVnd().denominator().toString()),
            c.roundingAdjustmentVnd().toString(),
            c.roundingRuleVersion()),
        line.explanation().sourceReferences().stream()
            .map(s -> new SourceReference(s.kind().name(), s.resourceId(), s.revision()))
            .toList());
  }

  private static String text(JsonNode n, String key) {
    var value = n.get(key);
    if (value == null || !value.isString()) throw invalid(key);
    return value.stringValue();
  }

  private static UUID uuid(String value, String field) {
    if (!value.matches(UUID_TEXT)) throw invalid(field);
    return UUID.fromString(value);
  }

  private static LocalDate date(String value, String field) {
    try {
      return LocalDate.parse(value, DATE);
    } catch (java.time.DateTimeException malformed) {
      throw invalid(field);
    }
  }

  private static DomainException invalid(String field) {
    return DomainException.validation(
        List.of(new ValidationError(field, "INVALID", "Invalid " + field + ".")));
  }
}
