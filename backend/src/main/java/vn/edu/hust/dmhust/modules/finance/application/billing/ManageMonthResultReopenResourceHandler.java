package vn.edu.hust.dmhust.modules.finance.application.billing;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.*;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.*;
import vn.edu.hust.dmhust.modules.finance.application.audit.FinanceAudit;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.application.input.FinanceJsonBody;
import vn.edu.hust.dmhust.modules.finance.application.port.read.*;
import vn.edu.hust.dmhust.modules.finance.contract.FinanceBillingGuard;
import vn.edu.hust.dmhust.modules.finance.domain.FinanceRequest;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.*;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;
import vn.edu.hust.dmhust.platform.error.*;

/**
 * HTTP entry of {@code POST /api/finance/billing-results/{resultId}/reopen}: the approved result
 * lifecycle. A completed (ISSUED or NO_CHARGE) result becomes a PREVIEW revision linked to a
 * retained source correction that keeps the original basis and coverage unchanged; an issued result
 * keeps its original invoice, lines, total and due date. The reopen publishes a zero-amount
 * result-state ledger event and {@code FINANCIAL_READINESS_CHANGED} under the same fence, and is
 * audited as {@code MONTH_RESULT_REOPENED}. Readiness then reports the month as unresolved.
 */
public final class ManageMonthResultReopenResourceHandler {
  public static final String OPERATION = "MONTH_RESULT_REOPEN_HTTP_V1";

  public record Reopen(
      UUID resultId,
      UUID requestId,
      long expectedRevision,
      UUID sourceCorrectionId,
      String reason) {
    public Reopen {
      Objects.requireNonNull(resultId);
      Objects.requireNonNull(requestId);
      Objects.requireNonNull(sourceCorrectionId);
      Objects.requireNonNull(reason);
    }
  }

  /** One case of the reopened result, from its retained basis and coverage. */
  public record Case(
      UUID studentAccountId, boolean complete, String totalVnd, List<String> reasons) {
    public Case {
      reasons = List.copyOf(reasons);
    }
  }

  public record Reopened(UUID id, String revision, boolean ready, List<Case> cases) {
    public Reopened {
      cases = List.copyOf(cases);
    }
  }

  private final TransactionTemplate transaction;
  private final Clock clock;
  private final FinanceActorGuard actors;
  private final RequestWriteRepository requests;
  private final MonthResultReadRepository results;
  private final SourceCorrectionReadRepository origins;
  private final FinanceBillingGuard guards;
  private final MonthResultWriteRepository writes;
  private final Consumer<AuditEntry> audit;
  private final ObjectReader reader;
  private final ObjectReader tree;
  private final ObjectWriter writer;

  public ManageMonthResultReopenResourceHandler(
      PlatformTransactionManager manager,
      Clock clock,
      FinanceActorGuard actors,
      RequestWriteRepository requests,
      MonthResultReadRepository results,
      SourceCorrectionReadRepository origins,
      FinanceBillingGuard guards,
      MonthResultWriteRepository writes,
      ObjectMapper json,
      Consumer<AuditEntry> audit) {
    transaction = new TransactionTemplate(Objects.requireNonNull(manager));
    this.clock = Objects.requireNonNull(clock);
    this.actors = Objects.requireNonNull(actors);
    this.requests = Objects.requireNonNull(requests);
    this.results = Objects.requireNonNull(results);
    this.origins = Objects.requireNonNull(origins);
    this.guards = Objects.requireNonNull(guards);
    this.writes = Objects.requireNonNull(writes);
    this.audit = Objects.requireNonNull(audit);
    reader =
        Objects.requireNonNull(json)
            .readerFor(Reopened.class)
            .with(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .with(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    tree =
        json.readerFor(JsonNode.class)
            .with(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
    writer = json.writer();
  }

  // TRACE: US-S2-F15-001 US-S2-F15-007 US-S2-F15-009 US-S2-F15-010 AC-S2-F15-001-01
  // AC-S2-F15-001-03 AC-S2-F15-007-01 AC-S2-F15-009-02 AC-S2-F15-010-01 BR-AUTH-03 BR-AUTH-04
  public Reopened reopenStream(FinanceJsonBody.Body body, Function<String, Reopen> parser) {
    var admitted = actors.requirePreflight(Operation.FINANCE_CHARGE_ADJUST);
    var text = FinanceJsonBody.read(body);
    try {
      return transaction.execute(status -> {
        var actor = actors.requireMutation(Operation.FINANCE_CHARGE_ADJUST);
        if (!admitted.equals(actor))
          throw new AccessDeniedException("Reopen actor changed during IO");
        var value = Objects.requireNonNull(parser.apply(text));
        var at = clock.instant().truncatedTo(ChronoUnit.MICROS);
        var key =
            new FinanceRequest(
                actor,
                OPERATION,
                value.resultId().toString(),
                value.requestId(),
                digest(value),
                at);
        var replay = requests.claim(key);
        if (replay.isPresent()) {
          Reopened original = Objects.requireNonNull(reader.readValue(replay.get()));
          if (!original.id().equals(value.resultId()))
            throw new IllegalStateException("Invalid original reopen response");
          return original;
        }
        var found = results.find(value.resultId()).orElseThrow(NoSuchElementException::new);
        guards.lock(Set.of(found.studentAccountId()));
        var current = results.find(value.resultId()).orElseThrow(NoSuchElementException::new);
        if (current.currentRevision().revision() != value.expectedRevision())
          throw DomainException.conflict(
              "REVISION_CONFLICT", "The month result has a newer revision.");
        if (!"ISSUED".equals(current.state()) && !"NO_CHARGE".equals(current.state()))
          throw correctionConflict("Only a completed month result can be reopened.");
        var origin =
            origins
                .find(value.sourceCorrectionId())
                .orElseThrow(() -> correctionConflict("The source correction is not retained."));
        if (origin.recordedAt().isAfter(at))
          throw correctionConflict("The source correction is not retained.");
        var retained = current.currentRevision();
        var done =
            writes.reopen(
                current.id(),
                retained.revision(),
                origin.id(),
                retained.basisJson(),
                retained.sourceCoverageJson(),
                actor,
                at);
        audit.accept(
            FinanceAudit.byFinanceStaff(
                actor,
                FinanceAudit.MONTH_RESULT_REOPENED,
                FinanceAudit.TARGET_MONTH_RESULT,
                current.id(),
                FinanceAudit.values(
                    "revision", retained.revision(),
                    "state", current.state(),
                    "invoiceId", current.originalInvoiceId().orElse(null)),
                FinanceAudit.values(
                    "revision", done.revision(),
                    "state", "PREVIEW",
                    "sourceCorrectionId", origin.id(),
                    "ledgerRevision", done.ledgerRevision()),
                value.reason(),
                FinanceAudit.monthStart(current.billingMonth())));
        var response =
            new Reopened(
                current.id(),
                Long.toString(done.revision()),
                false,
                List.of(caseOf(current.studentAccountId(), retained)));
        requests.complete(key, writer.writeValueAsString(response));
        return response;
      });
    } catch (DomainException | AccessDeniedException passThrough) {
      throw passThrough;
    } catch (RuntimeException failure) {
      var cause =
          failure instanceof InvalidDataAccessApiUsageException && failure.getCause() != null
              ? failure.getCause()
              : failure;
      if (cause instanceof NoSuchElementException) throw DomainException.notFound();
      if (cause instanceof IllegalArgumentException invalid) {
        if ("IDEMPOTENCY_CONFLICT".equals(invalid.getMessage()))
          throw DomainException.conflict(
              "IDEMPOTENCY_CONFLICT", "The request identity was used for other values.");
        if ("Stale revision or result is not completed".equals(invalid.getMessage()))
          throw DomainException.conflict(
              "REVISION_CONFLICT", "The month result has a newer revision.");
        if ("Unknown month result or unverified source correction".equals(invalid.getMessage()))
          throw correctionConflict("The source correction is not retained.");
      }
      throw failure;
    }
  }

  /** Completeness and total from the retained basis; the wire reasons of the invoice read. */
  private Case caseOf(UUID student, MonthResultReadRepository.Revision retained) {
    JsonNode coverage = tree.readValue(retained.sourceCoverageJson());
    JsonNode basis = tree.readValue(retained.basisJson());
    var complete = coverage != null && coverage.path("complete").asBoolean(false);
    var reasons = new TreeSet<String>();
    if (coverage != null && coverage.path("reasons").isArray())
      for (var reason : coverage.path("reasons"))
        reasons.add(
            switch (reason.asText()) {
              case "MISSING" -> "HISTORY_UNAVAILABLE";
              case "INCONSISTENT", "REVISION_MISMATCH" -> "SOURCE_CONFLICT";
              default -> "SOURCE_UNAVAILABLE";
            });
    if (!complete && reasons.isEmpty()) reasons.add("SOURCE_UNAVAILABLE");
    var total = basis == null ? null : basis.get("totalVnd");
    return new Case(
        student,
        complete,
        complete && total != null && total.isString() && total.asText().matches("0|[1-9][0-9]*")
            ? total.asText()
            : null,
        List.copyOf(reasons));
  }

  private static String digest(Reopen r) {
    var lines =
        List.of(
            r.resultId().toString(),
            Long.toString(r.expectedRevision()),
            r.sourceCorrectionId().toString(),
            r.reason());
    var payload = new StringBuilder("F15-MONTH-RESULT-REOPEN-HTTP:v1");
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
}
