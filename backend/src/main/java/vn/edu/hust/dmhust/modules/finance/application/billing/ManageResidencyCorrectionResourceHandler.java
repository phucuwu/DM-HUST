package vn.edu.hust.dmhust.modules.finance.application.billing;

import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.Consumer;
import java.util.function.Function;
import org.springframework.dao.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.*;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.application.billing.ManageMonthResultReopenResourceHandler.Case;
import vn.edu.hust.dmhust.modules.finance.application.billing.ManageMonthResultReopenResourceHandler.Reopened;
import vn.edu.hust.dmhust.modules.finance.application.billing.ReadCorrectionResultScopeHandler.*;
import vn.edu.hust.dmhust.modules.finance.application.input.FinanceJsonBody;
import vn.edu.hust.dmhust.modules.finance.application.port.read.AdjustmentReadRepository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.MonthResultReadRepository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.SourceCorrectionReadRepository;
import vn.edu.hust.dmhust.modules.finance.contract.FinanceBillingGuard;
import vn.edu.hust.dmhust.modules.finance.domain.*;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.RequestWriteRepository;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.platform.error.*;

/**
 * HTTP entry of {@code POST /api/finance/billing-results/{resultId}/residency-corrections}: a late
 * or corrected residency record of one student's month becomes a retained source correction and
 * takes its financial effect in the same guarded transaction.
 *
 * <p>The residency facts of a month are the student's C-09 segments and the billable nights each
 * utility share rests on. They are compared with the facts already accepted for the result: those
 * of the last residency correction, unless a preview was calculated after it. Equal facts are
 * refused and retain nothing, so a repeat or a race posts the difference once. The one exception is
 * a reading or tariff correction that already posted a residency change since withdrawn: equal
 * facts then still leave a difference to take back.
 */
public final class ManageResidencyCorrectionResourceHandler {
  public static final String OPERATION = "RESIDENCY_CORRECTION_HTTP_V1";
  public static final String SOURCE_KIND = "RESIDENCY";

  public record Correct(
      UUID resultId,
      UUID requestId,
      UUID sourceCorrectionId,
      long expectedRevision,
      UUID evidenceReference,
      String reason) {
    public Correct {
      Objects.requireNonNull(resultId);
      Objects.requireNonNull(requestId);
      Objects.requireNonNull(sourceCorrectionId);
      Objects.requireNonNull(evidenceReference);
      Objects.requireNonNull(reason);
    }
  }

  private final TransactionTemplate transaction;
  private final Clock clock;
  private final FinanceActorGuard actors;
  private final RequestWriteRepository requests;
  private final MonthResultReadRepository results;
  private final FinanceBillingGuard guards;
  private final MonthlyChargeAdmission admission;
  private final SourceCorrectionReadRepository origins;
  private final Consumer<SourceCorrection> saveOrigin;
  private final ManageCorrectionEffectHandler effects;
  private final AdjustmentReadRepository adjustments;
  private final MonthlyChargeBasis basis;
  private final ObjectReader reader;
  private final ObjectReader tree;
  private final ObjectWriter writer;

  public ManageResidencyCorrectionResourceHandler(
      PlatformTransactionManager manager,
      Clock clock,
      FinanceActorGuard actors,
      RequestWriteRepository requests,
      MonthResultReadRepository results,
      FinanceBillingGuard guards,
      MonthlyChargeAdmission admission,
      SourceCorrectionReadRepository origins,
      Consumer<SourceCorrection> saveOrigin,
      ManageCorrectionEffectHandler effects,
      AdjustmentReadRepository adjustments,
      ObjectMapper json) {
    transaction = new TransactionTemplate(Objects.requireNonNull(manager));
    this.clock = Objects.requireNonNull(clock);
    this.actors = Objects.requireNonNull(actors);
    this.requests = Objects.requireNonNull(requests);
    this.results = Objects.requireNonNull(results);
    this.guards = Objects.requireNonNull(guards);
    this.admission = Objects.requireNonNull(admission);
    this.origins = Objects.requireNonNull(origins);
    this.saveOrigin = Objects.requireNonNull(saveOrigin);
    this.effects = Objects.requireNonNull(effects);
    this.adjustments = Objects.requireNonNull(adjustments);
    basis = new MonthlyChargeBasis(json);
    reader =
        json.readerFor(Reopened.class)
            .with(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .with(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    tree =
        json.readerFor(JsonNode.class)
            .with(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
    writer = json.writer();
  }

  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-RT-03
  // TRACE: AC-S2-F15-004-06 AC-S2-F15-007-02
  public Reopened correctStream(FinanceJsonBody.Body body, Function<String, Correct> parser) {
    var admitted = actors.requirePreflight(Operation.FINANCE_CHARGE_ADJUST);
    var text = FinanceJsonBody.read(body);
    try {
      return transaction.execute(status -> {
        var actor = actors.requireMutation(Operation.FINANCE_CHARGE_ADJUST);
        if (!admitted.equals(actor))
          throw new AccessDeniedException("Residency correction actor changed during IO");
        var value = Objects.requireNonNull(parser.apply(text));
        var key =
            new FinanceRequest(
                actor,
                OPERATION,
                value.resultId().toString(),
                value.requestId(),
                digest(value),
                clock.instant().truncatedTo(ChronoUnit.MICROS));
        var replay = requests.claim(key);
        if (replay.isPresent()) {
          Reopened original = Objects.requireNonNull(reader.readValue(replay.get()));
          if (!original.id().equals(value.resultId()))
            throw new IllegalStateException("Invalid original residency correction response");
          return original;
        }
        var response = accept(actor, value);
        requests.complete(key, writer.writeValueAsString(response));
        return response;
      });
    } catch (DomainException | AccessDeniedException passThrough) {
      throw passThrough;
    } catch (DuplicateKeyException duplicate) {
      throw conflict("CORRECTION_CONFLICT", "The source correction identity is already used.");
    } catch (RuntimeException failure) {
      throw translate(failure);
    }
  }

  private Reopened accept(UUID actor, Correct value) {
    var student =
        results.find(value.resultId()).orElseThrow(NoSuchElementException::new).studentAccountId();
    guards.lock(Set.of(student));
    var current = results.find(value.resultId()).orElseThrow(NoSuchElementException::new);
    var revision = current.currentRevision();
    if (revision.revision() != value.expectedRevision())
      throw conflict("REVISION_CONFLICT", "The month result has a newer revision.");
    var month = current.billingMonth();
    var calculations = List.copyOf(admission.admit(month, Set.of(student), Set.of(student)));
    if (calculations.size() != 1)
      throw new IllegalStateException("Admission of one student returned another scope");
    var proof = basis.evaluate(calculations.getFirst());
    if (!proof.complete())
      throw conflict(
          "CORRECTION_CONFLICT", "Corrected charges cannot be recalculated from complete sources.");

    var last = origins.latest(SOURCE_KIND, current.id());
    long count = last.map(o -> Long.parseLong(part(o.correctedRevision(), 0))).orElse(0L);
    var accepted =
        last.filter(o -> o.recordedAt().isAfter(calculatedAt(current)))
            .map(o -> part(o.correctedRevision(), 1))
            .orElseGet(() -> facts(revision.basisJson()));
    var actual = facts(proof.previewJson());
    boolean unchanged = actual.equals(accepted);
    if (unchanged && !otherCorrectionPostedSince(current, last)) throw nothingChanged();

    var origin =
        new SourceCorrection(
            value.sourceCorrectionId(),
            SOURCE_KIND,
            current.id(),
            count + ":" + accepted,
            count + 1 + ":" + actual,
            value.evidenceReference(),
            value.reason(),
            actor,
            clock.instant().truncatedTo(ChronoUnit.MICROS));
    saveOrigin.accept(origin);
    var result =
        new Result(
            new Key(student, month),
            State.valueOf(current.state()),
            current.id(),
            revision.revision(),
            revision.id(),
            current.originalInvoiceId().orElse(null));
    var effect =
        effects.apply(
            actor,
            value.requestId(),
            value.reason(),
            origin,
            new Scope(List.of(result), MonthlyChargeBasis.digest("F15-ONE-RESULT:v1", List.of())));
    if (unchanged && (effect.adjustments() == null || effect.adjustments().adjustments().isEmpty()))
      throw nothingChanged();
    var done = results.find(current.id()).orElseThrow(NoSuchElementException::new);
    return new Reopened(
        done.id(),
        Long.toString(done.currentRevision().revision()),
        false,
        List.of(new Case(student, true, proof.total().toString(), List.of())));
  }

  private static DomainException nothingChanged() {
    return conflict("CORRECTION_CONFLICT", "The residency facts of the month have not changed.");
  }

  /** Whether the invoice's newest adjustment came from another source than the last residency. */
  private boolean otherCorrectionPostedSince(
      MonthResultReadRepository.Current current, Optional<SourceCorrection> last) {
    if (current.originalInvoiceId().isEmpty()) return false;
    var invoice = current.originalInvoiceId().get();
    var total = adjustments.history(invoice, 0, 1).orElseThrow().total();
    if (total == 0) return false;
    var newest =
        adjustments
            .history(invoice, Math.toIntExact(total - 1), 1)
            .orElseThrow()
            .adjustments()
            .getFirst();
    return last.map(o ->
            !newest.sourceCorrectionId().equals(o.id())
                && !newest.postedAt().isBefore(o.recordedAt()))
        .orElse(true);
  }

  /** When the retained basis was calculated: a reopen copies it into a newer revision. */
  private Instant calculatedAt(MonthResultReadRepository.Current current) {
    var history =
        results
            .history(current.id(), (int) ((current.historyCount() - 1) / 100), 100)
            .orElseThrow(NoSuchElementException::new)
            .revisions();
    var at = current.currentRevision().recordedAt();
    for (var earlier : history.reversed()) {
      if (!earlier.basisJson().equals(current.currentRevision().basisJson())) break;
      at = earlier.recordedAt();
    }
    return at;
  }

  /** A digest of what the residency record contributes to one student's charges. */
  private String facts(String basisJson) {
    JsonNode saved = tree.readValue(basisJson);
    var facts = new ArrayList<String>();
    for (var s : saved.path("sources").path("residency").path("segments"))
      facts.add(fields(s, "stayId", "roomId", "from", "toExclusive", "status", "heldPlace"));
    for (var line : saved.path("lines")) {
      if (BillingIssueRecord.Kind.RENT.name().equals(line.path("kind").asString())) continue;
      JsonNode exact = tree.readValue(line.path("exactBasisJson").asString());
      facts.add(
          fields(line, "roomId", "kind", "nights")
              + "|"
              + exact.path("calculation").path("roomBillableNights").asString());
    }
    Collections.sort(facts);
    return MonthlyChargeBasis.digest("F15-RESIDENCY-FACTS:v1", facts);
  }

  private static String fields(JsonNode node, String... names) {
    var text = new StringJoiner("|");
    for (var name : names) text.add(node.path(name).asString());
    return text.toString();
  }

  private static String part(String revision, int index) {
    return revision.split(":", 2)[index];
  }

  private static RuntimeException translate(RuntimeException failure) {
    var cause =
        failure instanceof InvalidDataAccessApiUsageException && failure.getCause() != null
            ? failure.getCause()
            : failure;
    if (cause instanceof ManageCorrectionEffectHandler.EffectRefusedException)
      return conflict(
          "CORRECTION_CONFLICT", "Corrected charges cannot be recalculated from complete sources.");
    if (cause instanceof MonthlyChargeAdmission.SourceChanged)
      return conflict("CONCURRENT_RETRY", "The sources changed; retry the correction.");

    if (cause instanceof NoSuchElementException) return DomainException.notFound();
    if (cause instanceof IllegalArgumentException invalid) {
      var message = String.valueOf(invalid.getMessage());
      if (message.equals("IDEMPOTENCY_CONFLICT"))
        return conflict("IDEMPOTENCY_CONFLICT", "The request identity was used for other values.");
      if (message.contains("evidence"))
        return conflict("CORRECTION_CONFLICT", "The correction evidence is not usable.");
      return DomainException.validation(
          List.of(new ValidationError("correction", "INVALID", "Invalid residency correction.")));
    }
    return failure;
  }

  private static String digest(Correct c) {
    var payload = new StringBuilder("F15-RESIDENCY-CORRECTION-HTTP:v1");
    for (var line :
        List.of(
            c.resultId().toString(),
            c.sourceCorrectionId().toString(),
            Long.toString(c.expectedRevision()),
            c.evidenceReference().toString(),
            c.reason())) payload.append('\n').append(line.length()).append(':').append(line);
    return Sha256.hex(payload);
  }

  private static DomainException conflict(String code, String message) {
    return DomainException.conflict(code, message);
  }
}
