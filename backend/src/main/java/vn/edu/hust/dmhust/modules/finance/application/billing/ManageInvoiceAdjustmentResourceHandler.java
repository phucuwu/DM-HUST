package vn.edu.hust.dmhust.modules.finance.application.billing;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.Function;
import org.springframework.dao.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.*;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.application.input.FinanceJsonBody;
import vn.edu.hust.dmhust.modules.finance.application.port.read.*;
import vn.edu.hust.dmhust.modules.finance.contract.FinanceBillingGuard;
import vn.edu.hust.dmhust.modules.finance.domain.FinanceRequest;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.RequestWriteRepository;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.platform.error.*;

/**
 * HTTP entry of {@code POST /api/finance/invoices/{invoiceId}/adjustments}. The client names the
 * retained source correction and the delta it expects; the server recalculates the student-month
 * through {@link MonthlyChargeAdmission} and posts only the exact difference against the posted
 * adjusted charges, once per invoice and source correction. A delta that differs from the server's,
 * a zero difference, an incomplete source or a stale invoice revision posts nothing.
 *
 * <p>{@code expectedRevision} is the ledger revision of the invoice read the client acted on (the
 * invoice detail's {@code revision}): it must cover every posting of this invoice and must not be
 * ahead of the publication head.
 */
public final class ManageInvoiceAdjustmentResourceHandler {
  public static final String OPERATION = "INVOICE_ADJUST_HTTP_V1";

  public record Adjust(
      UUID invoiceId,
      UUID requestId,
      long expectedRevision,
      UUID sourceCorrectionId,
      LocalDate serviceMonth,
      BigInteger deltaVnd,
      String reason) {
    public Adjust {
      Objects.requireNonNull(invoiceId);
      Objects.requireNonNull(requestId);
      Objects.requireNonNull(sourceCorrectionId);
      Objects.requireNonNull(serviceMonth);
      Objects.requireNonNull(deltaVnd);
      Objects.requireNonNull(reason);
    }
  }

  /** The posted adjustment as the offered wire shape needs it; also the replayed response. */
  public record Posted(
      UUID id, UUID invoiceId, Instant postedAt, String deltaVnd, String reason, String revision) {}

  private final TransactionTemplate transaction;
  private final Clock clock;
  private final FinanceActorGuard actors;
  private final RequestWriteRepository requests;
  private final InvoiceReadRepository invoices;
  private final SourceCorrectionReadRepository origins;
  private final FinanceBillingGuard guards;
  private final BillingIssueSelectionReadRepository selections;
  private final ManageCorrectionEffectHandler recalculation;
  private final ManageAdjustmentHandler adjustments;
  private final ObjectReader reader;
  private final ObjectWriter writer;

  public ManageInvoiceAdjustmentResourceHandler(
      PlatformTransactionManager manager,
      Clock clock,
      FinanceActorGuard actors,
      RequestWriteRepository requests,
      InvoiceReadRepository invoices,
      SourceCorrectionReadRepository origins,
      FinanceBillingGuard guards,
      BillingIssueSelectionReadRepository selections,
      ManageCorrectionEffectHandler recalculation,
      ManageAdjustmentHandler adjustments,
      ObjectMapper json) {
    transaction = new TransactionTemplate(Objects.requireNonNull(manager));
    this.clock = Objects.requireNonNull(clock);
    this.actors = Objects.requireNonNull(actors);
    this.requests = Objects.requireNonNull(requests);
    this.invoices = Objects.requireNonNull(invoices);
    this.origins = Objects.requireNonNull(origins);
    this.guards = Objects.requireNonNull(guards);
    this.selections = Objects.requireNonNull(selections);
    this.recalculation = Objects.requireNonNull(recalculation);
    this.adjustments = Objects.requireNonNull(adjustments);
    reader =
        Objects.requireNonNull(json)
            .readerFor(Posted.class)
            .with(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .with(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    writer = json.writer();
  }

  // TRACE: US-S2-F15-001 US-S2-F15-007 AC-S2-F15-001-01 AC-S2-F15-001-03 AC-S2-F15-007-01
  // AC-S2-F15-007-02 BR-AUTH-03 BR-AUTH-04 BR-RT-03
  public Posted adjustStream(FinanceJsonBody.Body body, Function<String, Adjust> parser) {
    var admitted = actors.requirePreflight(Operation.FINANCE_CHARGE_ADJUST);
    var text = FinanceJsonBody.read(body);
    try {
      return transaction.execute(status -> {
        var actor = actors.requireMutation(Operation.FINANCE_CHARGE_ADJUST);
        if (!admitted.equals(actor))
          throw new AccessDeniedException("Adjustment actor changed during IO");
        var value = Objects.requireNonNull(parser.apply(text));
        var at = clock.instant().truncatedTo(ChronoUnit.MICROS);
        var key =
            new FinanceRequest(
                actor,
                OPERATION,
                value.invoiceId().toString(),
                value.requestId(),
                digest(value),
                at);
        var replay = requests.claim(key);
        if (replay.isPresent()) {
          Posted original = Objects.requireNonNull(reader.readValue(replay.get()));
          if (!original.invoiceId().equals(value.invoiceId()))
            throw new IllegalStateException("Invalid original adjustment response");
          return original;
        }
        var identity =
            invoices.identify(value.invoiceId()).orElseThrow(NoSuchElementException::new);
        if (!identity.billingMonth().equals(value.serviceMonth())) throw invalid("serviceMonth");
        guards.lock(Set.of(identity.studentAccountId()));
        var position =
            invoices.ledgerPosition(value.invoiceId()).orElseThrow(NoSuchElementException::new);
        if (value.expectedRevision() < position.invoiceRevision()
            || value.expectedRevision() > position.headRevision())
          throw DomainException.conflict(
              "REVISION_CONFLICT", "The invoice has postings after the expected revision.");
        var origin =
            origins
                .find(value.sourceCorrectionId())
                .orElseThrow(() -> correctionConflict("The source correction is not retained."));
        if (origin.recordedAt().isAfter(at))
          throw correctionConflict("The source correction is not retained.");
        var selection =
            List.copyOf(
                selections.read(identity.billingMonth(), Set.of(identity.studentAccountId())));
        if (selection.size() != 1 || !value.invoiceId().equals(selection.getFirst().invoiceId()))
          throw correctionConflict("The invoice is not the current result of its month.");
        var corrected =
            recalculation.recalculatedTotal(identity.studentAccountId(), identity.billingMonth());
        var outcome =
            adjustments.apply(
                actor,
                value.requestId(),
                origin.id(),
                List.of(new ManageAdjustmentHandler.Target(value.invoiceId(), corrected)),
                value.reason());
        if (outcome.adjustments().size() != 1)
          throw correctionConflict("The recalculated charges equal the posted charges.");
        var posted = outcome.adjustments().getFirst();
        if (!posted.amount().equals(value.deltaVnd()))
          throw correctionConflict("The delta differs from the recalculated difference.");
        var response =
            new Posted(
                posted.id(),
                posted.invoiceId(),
                posted.postedAt(),
                posted.amount().toString(),
                posted.reason(),
                Long.toString(posted.ledgerRevision()));
        requests.complete(key, writer.writeValueAsString(response));
        return response;
      });
    } catch (DomainException | AccessDeniedException passThrough) {
      throw passThrough;
    } catch (DuplicateKeyException duplicate) {
      throw correctionConflict("The source correction already adjusted this invoice.");
    } catch (RuntimeException failure) {
      throw translate(failure);
    }
  }

  private static RuntimeException translate(RuntimeException failure) {
    var cause =
        failure instanceof InvalidDataAccessApiUsageException && failure.getCause() != null
            ? failure.getCause()
            : failure;
    if (cause instanceof ManageCorrectionEffectHandler.EffectRefusedException)
      return correctionConflict("Corrected charges cannot be recalculated from complete sources.");
    if (cause instanceof NoSuchElementException) return DomainException.notFound();
    if (cause instanceof IllegalArgumentException invalid) {
      if ("IDEMPOTENCY_CONFLICT".equals(invalid.getMessage()))
        return DomainException.conflict(
            "IDEMPOTENCY_CONFLICT", "The request identity was used for other values.");
      if (String.valueOf(invalid.getMessage()).contains("Duplicate"))
        return correctionConflict("The source correction already adjusted this invoice.");
      return DomainException.validation(
          List.of(new ValidationError("adjustment", "INVALID", "Invalid adjustment.")));
    }
    return failure;
  }

  private static String digest(Adjust a) {
    var lines =
        List.of(
            a.invoiceId().toString(),
            Long.toString(a.expectedRevision()),
            a.sourceCorrectionId().toString(),
            a.serviceMonth().toString(),
            a.deltaVnd().toString(),
            a.reason());
    var payload = new StringBuilder("F15-INVOICE-ADJUST-HTTP:v1");
    for (var line : lines) payload.append('\n').append(line.length()).append(':').append(line);
    try {
      return HexFormat.of()
          .formatHex(
              MessageDigest.getInstance("SHA-256")
                  .digest(payload.toString().getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException error) {
      throw new IllegalStateException("SHA-256 unavailable", error);
    }
  }

  private static DomainException correctionConflict(String message) {
    return DomainException.conflict("CORRECTION_CONFLICT", message);
  }

  private static DomainException invalid(String field) {
    return DomainException.validation(
        List.of(new ValidationError(field, "INVALID", "Invalid " + field + ".")));
  }
}
