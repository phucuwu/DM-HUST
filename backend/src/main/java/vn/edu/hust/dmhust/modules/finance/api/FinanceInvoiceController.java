package vn.edu.hust.dmhust.modules.finance.api;

import io.swagger.v3.oas.annotations.*;
import io.swagger.v3.oas.annotations.media.*;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;
import vn.edu.hust.dmhust.modules.finance.application.billing.ReadInvoiceAdjustmentHandler;
import vn.edu.hust.dmhust.modules.finance.application.billing.ReadInvoiceHandler;
import vn.edu.hust.dmhust.modules.finance.application.port.read.AdjustmentAtReadRepository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.InvoiceSnapshotReadRepository;
import vn.edu.hust.dmhust.platform.error.*;
import vn.edu.hust.dmhust.platform.web.ApiResponse;

@RestController
@RequestMapping("/api/finance/invoices")
@ConditionalOnProperty(
    name = {"dms.finance.reference-api.enabled", "dms.finance.adjustment-read-api.enabled"},
    havingValue = "true")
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
public class FinanceInvoiceController {
  @Schema(name = "FinanceAdjustment")
  public record Adjustment(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID invoiceId,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant postedAt,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, pattern = "^(?:0|-?[1-9][0-9]{0,27})$")
          String deltaVnd,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1, maxLength = 1000)
          String reason,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1, maxLength = 128)
          String revision) {}

  @Schema(name = "FinanceAdjustmentPage")
  public record Page(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<Adjustment> items,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "0") int page,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "1", maximum = "100") int size,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "0") long totalElements,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "0") long totalPages,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
          FinanceBalanceReferenceController.Reference financialReference) {
    public Page {
      items = List.copyOf(items);
    }
  }

  @Schema(name = "FinanceAdjustmentPageEnvelope")
  public record PageEnvelope(
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean success,
      @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Page data,
      @Schema(
              requiredMode = Schema.RequiredMode.REQUIRED,
              types = {"string", "null"})
          String message) {}

  private final ReadInvoiceAdjustmentHandler reads;
  private final ReadInvoiceHandler invoices;

  public FinanceInvoiceController(ReadInvoiceAdjustmentHandler reads, ReadInvoiceHandler invoices) {
    this.reads = reads;
    this.invoices = invoices;
  }

  public record Rational(String numerator, String denominator) {}

  public record Calculation(
      Instant periodStart,
      Instant periodEnd,
      String unit,
      String quantity,
      String unitRateVnd,
      int residentBillableNights,
      int actualMonthDays,
      Integer roomBillableNights,
      String roomConsumption,
      String roundedRoomChargeVnd,
      Rational exactAmountVnd,
      String roundingAdjustmentVnd,
      String roundingRuleVersion) {}

  public record SourceReference(String kind, UUID resourceId, String revision) {}

  public record InvoiceLine(
      UUID id,
      UUID roomId,
      UUID roomTypeId,
      LocalDate serviceMonth,
      String kind,
      String amountVnd,
      String sourceRevision,
      Calculation calculation,
      List<SourceReference> sourceReferences) {
    public InvoiceLine {
      sourceReferences = List.copyOf(sourceReferences);
    }
  }

  public record KnownAmounts(
      String netAdjustmentsVnd, String netReceiptsVnd, String outstandingVnd, String creditVnd) {}

  @Schema(name = "FinanceInvoice")
  public record Invoice(
      UUID id,
      UUID studentAccountId,
      LocalDate billingMonth,
      String reference,
      Instant issuedAt,
      LocalDate dueDate,
      String originalTotalVnd,
      String netAdjustmentsVnd,
      String netReceiptsVnd,
      String outstandingVnd,
      String creditVnd,
      Instant asOf,
      boolean complete,
      String revision,
      List<InvoiceLine> lines,
      KnownAmounts knownAmounts,
      List<String> completenessReasons,
      FinanceBalanceReferenceController.Reference financialReference) {
    public Invoice {
      lines = List.copyOf(lines);
      completenessReasons = List.copyOf(completenessReasons);
    }
  }

  @Schema(name = "FinanceInvoicePage")
  public record InvoicePage(
      List<Invoice> items,
      int page,
      int size,
      long totalElements,
      long totalPages,
      FinanceBalanceReferenceController.Reference financialReference) {
    public InvoicePage {
      items = List.copyOf(items);
    }
  }

  public record InvoiceEnvelope(boolean success, Invoice data, String message) {}

  public record InvoicePageEnvelope(boolean success, InvoicePage data, String message) {}

  @Operation(
      operationId = "readFinanceInvoice",
      summary = "Read original invoice provenance and posted amounts at one financial cut")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      content = @Content(schema = @Schema(implementation = InvoiceEnvelope.class)))
  @GetMapping(value = "/{invoiceId}", produces = "application/json")
  // TRACE: US-S2-F15-008 AC-S2-F15-008-03 AC-S2-F15-008-04
  public ApiResponse<Invoice> invoice(
      @PathVariable String invoiceId,
      @RequestParam(required = false) String referenceId,
      @RequestParam(required = false) String asOf) {
    var result =
        invoices.read(() ->
            query(
                FinanceRequestValues.uuid(invoiceId, "invoiceId"),
                null,
                null,
                "0",
                "1",
                "id,asc",
                referenceId,
                asOf));
    return ApiResponse.ok(invoice(result.items().getFirst(), result.reference()));
  }

  @Operation(
      operationId = "listFinanceInvoices",
      summary = "Read a stable invoice page with retained financial reference")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      content = @Content(schema = @Schema(implementation = InvoicePageEnvelope.class)))
  @GetMapping(produces = "application/json")
  // TRACE: US-S2-F15-008 AC-S2-F15-008-03 AC-S2-F15-008-04
  public ApiResponse<InvoicePage> invoicePage(
      @RequestParam(defaultValue = "0") String page,
      @RequestParam(defaultValue = "20") String size,
      @RequestParam(defaultValue = "issuedAt,desc") String sort,
      @RequestParam(required = false) String studentAccountId,
      @RequestParam(required = false) String billingMonth,
      @RequestParam(required = false) String referenceId,
      @RequestParam(required = false) String asOf) {
    var result =
        invoices.read(
            () -> query(null, studentAccountId, billingMonth, page, size, sort, referenceId, asOf));
    return ApiResponse.ok(
        new InvoicePage(
            result.items().stream().map(i -> invoice(i, result.reference())).toList(),
            result.page(),
            result.size(),
            result.total(),
            result.total() / result.size() + (result.total() % result.size() == 0 ? 0 : 1),
            reference(result.reference())));
  }

  private static ReadInvoiceHandler.Query query(
      UUID id,
      String student,
      String month,
      String page,
      String size,
      String sort,
      String ref,
      String asOf) {
    InvoiceSnapshotReadRepository.Sort order =
        switch (sort) {
          case "issuedAt,asc" -> InvoiceSnapshotReadRepository.Sort.ISSUED_ASC;
          case "issuedAt,desc" -> InvoiceSnapshotReadRepository.Sort.ISSUED_DESC;
          case "id,asc" -> InvoiceSnapshotReadRepository.Sort.ID_ASC;
          case "id,desc" -> InvoiceSnapshotReadRepository.Sort.ID_DESC;
          default -> throw invalid("sort");
        };
    try {
      return new ReadInvoiceHandler.Query(
          id,
          student == null ? null : FinanceRequestValues.uuid(student, "studentAccountId"),
          month == null ? null : LocalDate.parse(month),
          number(page, "page", 0, Integer.MAX_VALUE),
          number(size, "size", 1, 100),
          order,
          ref == null ? null : FinanceRequestValues.uuid(ref, "referenceId"),
          asOf == null ? null : Instant.parse(asOf));
    } catch (java.time.DateTimeException bad) {
      throw invalid("date");
    }
  }

  private static FinanceBalanceReferenceController.Reference reference(
      vn.edu.hust.dmhust.modules.finance.domain.FinancialReadReference r) {
    return new FinanceBalanceReferenceController.Reference(
        r.id(), r.asOf(), Long.toString(r.ledgerRevision()));
  }

  private static String value(Object amount) {
    return amount == null ? null : amount.toString();
  }

  private static Invoice invoice(
      ReadInvoiceHandler.Invoice item,
      vn.edu.hust.dmhust.modules.finance.domain.FinancialReadReference ref) {
    var source = item.original();
    var b = source.balance();
    var lines =
        item.lines().stream()
            .map(line -> {
              var l = line.original();
              var c = line.explanation().calculation();
              var unit =
                  switch (c.unit()) {
                    case RESIDENT_NIGHT -> "resident-night";
                    case KWH -> "kWh";
                    case M3 -> "m3";
                  };
              var calc =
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
                      value(c.roundedRoomChargeVnd()),
                      new Rational(
                          value(c.exactAmountVnd().numerator()),
                          value(c.exactAmountVnd().denominator())),
                      value(c.roundingAdjustmentVnd()),
                      c.roundingRuleVersion());
              return new InvoiceLine(
                  l.id(),
                  l.roomId(),
                  l.roomTypeId(),
                  l.serviceMonth(),
                  l.kind().name(),
                  value(l.roundedAmount()),
                  source.basisRevision().toString(),
                  calc,
                  line.explanation().sourceReferences().stream()
                      .map(s -> new SourceReference(s.kind().name(), s.resourceId(), s.revision()))
                      .toList());
            })
            .toList();
    var reasons =
        b.completenessReasons().stream()
            .map(r ->
                switch (r) {
                  case MISSING -> "HISTORY_UNAVAILABLE";
                  case INCONSISTENT, REVISION_MISMATCH -> "SOURCE_CONFLICT";
                  case UNAVAILABLE -> "SOURCE_UNAVAILABLE";
                })
            .sorted()
            .distinct()
            .toList();
    return new Invoice(
        b.invoiceId(),
        b.studentAccountId(),
        b.billingMonth(),
        b.invoiceReference(),
        source.issuedAt(),
        b.dueDate(),
        value(b.originalTotal()),
        value(b.netAdjustments()),
        value(b.netReceipts()),
        value(b.positiveOutstanding()),
        value(b.credit()),
        ref.asOf(),
        b.complete(),
        Long.toString(ref.ledgerRevision()),
        lines,
        new KnownAmounts(
            value(b.knownAmounts().netAdjustments()),
            value(b.knownAmounts().netReceipts()),
            b.complete() ? value(b.positiveOutstanding()) : null,
            b.complete() ? value(b.credit()) : null),
        reasons,
        reference(ref));
  }

  @Operation(
      operationId = "listFinanceInvoiceAdjustments",
      summary = "Read posted adjustments at one retained financial cut")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Posted adjustment history at one retained cut",
      content =
          @Content(
              mediaType = "application/json",
              schema = @Schema(implementation = PageEnvelope.class)))
  @GetMapping(value = "/{invoiceId}/adjustments", produces = "application/json")
  // TRACE: US-S2-F15-001
  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F15-007 AC-S2-F15-007-01
  // TRACE: US-S2-F15-008 AC-S2-F15-008-03
  public ApiResponse<Page> adjustments(
      @Parameter(schema = @Schema(format = "uuid")) @PathVariable String invoiceId,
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
                      allowableValues = {"postedAt,asc", "postedAt,desc", "id,asc"},
                      defaultValue = "postedAt,asc"))
          @RequestParam(defaultValue = "postedAt,asc")
          String sort,
      @Parameter(schema = @Schema(format = "uuid")) @RequestParam(required = false)
          String referenceId) {
    var value =
        reads.read(() ->
            new ReadInvoiceAdjustmentHandler.Query(
                FinanceRequestValues.uuid(invoiceId, "invoiceId"),
                number(page, "page", 0, Integer.MAX_VALUE),
                number(size, "size", 1, 100),
                sort(sort),
                referenceId == null
                    ? null
                    : FinanceRequestValues.uuid(referenceId, "referenceId")));
    var p = value.page();
    var r = value.reference();
    return ApiResponse.ok(
        new Page(
            p.adjustments().stream()
                .map(a ->
                    new Adjustment(
                        a.id(),
                        a.invoiceId(),
                        a.postedAt(),
                        a.amount().toString(),
                        a.reason(),
                        Long.toString(a.ledgerRevision())))
                .toList(),
            p.page(),
            p.size(),
            p.total(),
            p.total() / p.size() + (p.total() % p.size() == 0 ? 0 : 1),
            new FinanceBalanceReferenceController.Reference(
                r.id(), r.asOf(), Long.toString(r.ledgerRevision()))));
  }

  private static AdjustmentAtReadRepository.Sort sort(String value) {
    return switch (value) {
      case "postedAt,asc" -> AdjustmentAtReadRepository.Sort.POSTED_ASC;
      case "postedAt,desc" -> AdjustmentAtReadRepository.Sort.POSTED_DESC;
      case "id,asc" -> AdjustmentAtReadRepository.Sort.ID_ASC;
      default -> throw invalid("sort");
    };
  }

  private static int number(String text, String field, int min, int max) {
    try {
      if (!text.matches("[0-9]{1,10}")) throw invalid(field);
      int n = Integer.parseInt(text);
      if (n < min || n > max) throw invalid(field);
      return n;
    } catch (NumberFormatException bad) {
      throw invalid(field);
    }
  }

  private static DomainException invalid(String field) {
    return DomainException.validation(
        List.of(new ValidationError(field, "INVALID", "Invalid " + field + ".")));
  }
}
