package vn.edu.hust.dmhust.modules.finance.application.metering;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.*;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.*;
import vn.edu.hust.dmhust.modules.finance.application.audit.FinanceAudit;
import vn.edu.hust.dmhust.modules.finance.application.billing.ReadCorrectionResultScopeHandler;
import vn.edu.hust.dmhust.modules.finance.application.billing.ReadCorrectionResultScopeHandler.Scope;
import vn.edu.hust.dmhust.modules.finance.application.port.read.ReadingReadRepository;
import vn.edu.hust.dmhust.modules.finance.contract.FinanceBillingGuard;
import vn.edu.hust.dmhust.modules.finance.domain.*;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.*;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;

/**
 * Internal reading-correction command boundary. It is not an HTTP adapter: the caller supplies
 * fresh Finance authorization and an explicitly admitted result scope. The command claims request
 * replay, takes the student billing guards and the meter guard in the agreed order, rechecks the
 * admitted result scope and the actual correction source, then writes the retained origin and the
 * append-only reading revision in the caller transaction.
 *
 * <p>When the admitted scope contains generated results (PREVIEW, NO_CHARGE, ISSUED or a reopened
 * preview), the caller must supply the financial effect that invalidates, reopens or adjusts them
 * in the same transaction. Without it the command refuses instead of leaving stale results behind.
 * Corrected charge calculation is not performed here.
 *
 * <p>A correction may re-record the closing observation of a retained full cycle (decision ROLL-1,
 * record 29). The new revision then keeps a ROLLOVER proof as its own evidence, while the
 * CORRECTION evidence stays on the retained origin: either the unchanged proof it inherits, when
 * the time and value stay the same, or a replacement proof the command names for the corrected
 * interval. Both are revalidated against the rollover rules by {@link ReadingCorrectionPolicy}; any
 * other change to a retained cycle is refused.
 */
public final class ManageReadingCorrectionHandler {
  public static final String OPERATION = "READING_CORRECT_V1";
  private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");

  public record Command(
      UUID actor,
      UUID requestId,
      UUID readingId,
      long expectedRevision,
      Instant observedAt,
      BigDecimal value,
      UUID evidenceReference,
      String reason,
      ReadCorrectionResultScopeHandler.Request scope,
      String expectedScopeToken,
      UUID rolloverEvidence) {
    /** A correction without a replacement ROLLOVER proof. */
    public Command(
        UUID actor,
        UUID requestId,
        UUID readingId,
        long expectedRevision,
        Instant observedAt,
        BigDecimal value,
        UUID evidenceReference,
        String reason,
        ReadCorrectionResultScopeHandler.Request scope,
        String expectedScopeToken) {
      this(
          actor,
          requestId,
          readingId,
          expectedRevision,
          observedAt,
          value,
          evidenceReference,
          reason,
          scope,
          expectedScopeToken,
          null);
    }

    public Command {
      Objects.requireNonNull(actor);
      Objects.requireNonNull(requestId);
      Objects.requireNonNull(readingId);
      Objects.requireNonNull(observedAt);
      Objects.requireNonNull(value);
      Objects.requireNonNull(evidenceReference);
      Objects.requireNonNull(scope);
      if (expectedRevision < 1
          || expectedRevision == Long.MAX_VALUE
          || reason == null
          || reason.isBlank()
          || reason.codePointCount(0, reason.length()) > 1000
          || expectedScopeToken == null
          || !expectedScopeToken.matches("[0-9a-f]{64}")
          || evidenceReference.equals(rolloverEvidence))
        throw new IllegalArgumentException("Invalid reading correction command");
    }
  }

  /** Facts handed to the caller's financial effect inside the same transaction. */
  public record Admitted(
      SourceCorrection origin, ReadReadingCorrectionSourceHandler.Source source, Scope scope) {}

  @FunctionalInterface
  public interface FinancialEffect {
    void apply(Admitted admitted);
  }

  public record Interval(Instant from, Instant to, String quantity, UUID rolloverEvidence) {}

  public record AffectedResult(
      UUID studentAccountId,
      LocalDate billingMonth,
      String state,
      UUID resultId,
      long revision,
      UUID currentRevisionId,
      UUID originalInvoiceId) {}

  public record Outcome(
      UUID readingId,
      UUID sourceCorrectionId,
      long previousRevision,
      long correctedRevision,
      Instant observedAt,
      String value,
      Instant recordedAt,
      String scopeToken,
      List<Interval> intervals,
      List<AffectedResult> results) {
    public Outcome {
      Objects.requireNonNull(readingId);
      Objects.requireNonNull(sourceCorrectionId);
      intervals = List.copyOf(intervals);
      results = List.copyOf(results);
    }
  }

  public enum Reason {
    STALE_REVISION,
    SOURCE_REFUSED,
    SCOPE_MISMATCH,
    FINANCIAL_EFFECT_REQUIRED,
    ROLLOVER_LINEAGE_UNSUPPORTED
  }

  /** Typed refusal before any source write; {@code detail} is an internal policy token. */
  public static final class CorrectionRefusedException extends IllegalStateException {
    private final Reason reason;
    private final String detail;

    public CorrectionRefusedException(Reason reason, String detail) {
      super("Reading correction refused: " + Objects.requireNonNull(reason));
      this.reason = reason;
      this.detail = detail;
    }

    public Reason reason() {
      return reason;
    }

    public Optional<String> detail() {
      return Optional.ofNullable(detail);
    }
  }

  @FunctionalInterface
  private interface CorrectReading {
    void apply(
        UUID readingId,
        long expectedRevision,
        MeterReadingPolicy.Reading replacement,
        SourceCorrection origin,
        UUID revisionEvidence);
  }

  private final TransactionTemplate transaction;
  private final Clock clock;
  private final RequestWriteRepository requests;
  private final FinanceBillingGuard billingGuard;
  private final java.util.function.Function<Set<UUID>, Set<UUID>> lockMeters;
  private final ReadingReadRepository readings;
  private final ReadReadingCorrectionSourceHandler sources;
  private final ReadCorrectionResultScopeHandler scopes;
  private final java.util.function.Consumer<SourceCorrection> insertOrigin;
  private final CorrectReading correctReading;
  private final java.util.function.Consumer<AuditEntry> audit;
  private final ObjectReader reader;
  private final ObjectWriter writer;

  public ManageReadingCorrectionHandler(
      PlatformTransactionManager manager,
      Clock clock,
      RequestWriteRepository requests,
      FinanceBillingGuard billingGuard,
      MeterWriteRepository meters,
      ReadingReadRepository readings,
      ReadReadingCorrectionSourceHandler sources,
      ReadCorrectionResultScopeHandler scopes,
      SourceCorrectionWriteRepository origins,
      ReadingWriteRepository readingWrites,
      ObjectMapper json,
      java.util.function.Consumer<AuditEntry> audit) {
    transaction = new TransactionTemplate(Objects.requireNonNull(manager));
    transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_MANDATORY);
    this.clock = Objects.requireNonNull(clock);
    this.requests = Objects.requireNonNull(requests);
    this.billingGuard = Objects.requireNonNull(billingGuard);
    lockMeters = Objects.requireNonNull(meters)::lock;
    this.readings = Objects.requireNonNull(readings);
    this.sources = Objects.requireNonNull(sources);
    this.scopes = Objects.requireNonNull(scopes);
    insertOrigin = Objects.requireNonNull(origins)::insert;
    correctReading = Objects.requireNonNull(readingWrites)::correct;
    this.audit = Objects.requireNonNull(audit);
    reader =
        Objects.requireNonNull(json)
            .readerFor(Outcome.class)
            .with(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .with(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    writer = json.writer();
  }

  // TRACE: US-S2-F15-002 US-S2-F15-007 AC-S2-F15-002-08 AC-S2-F15-007-02
  // TRACE: US-S2-F15-010 AC-S2-F15-010-01
  public Outcome correct(Command command, FinancialEffect effect) {
    Objects.requireNonNull(command);
    var at = clock.instant().truncatedTo(ChronoUnit.MICROS);
    var key =
        new FinanceRequest(
            command.actor(),
            OPERATION,
            command.readingId().toString(),
            command.requestId(),
            digest(command),
            at);
    return transaction.execute(status -> {
      if (!TransactionSynchronizationManager.isActualTransactionActive()
          || TransactionSynchronizationManager.isCurrentTransactionReadOnly())
        throw new IllegalStateException(
            "Reading correction requires an authorized caller write transaction");
      var replay = requests.claim(key);
      if (replay.isPresent()) {
        Outcome original = Objects.requireNonNull(reader.readValue(replay.get()));
        if (!original.readingId().equals(command.readingId()))
          throw new IllegalStateException("Invalid original reading correction snapshot");
        return original;
      }
      var admitted = command.scope().admitted();
      if (admitted.size() > ReadCorrectionResultScopeHandler.LIMIT
          || command.scope().roomIds().size() > ReadCorrectionResultScopeHandler.LIMIT)
        // Refuse before taking any guard for an oversized student set.
        throw new ReadCorrectionResultScopeHandler.ScopeRefusedException(
            ReadCorrectionResultScopeHandler.Refusal.TOO_LARGE, List.of());
      var meterId =
          readings
              .find(command.readingId())
              .orElseThrow(() -> new IllegalArgumentException("Unknown reading"))
              .meterId();
      var students = new HashSet<UUID>();
      admitted.forEach(k -> students.add(k.studentAccountId()));
      billingGuard.lock(Set.copyOf(students));
      if (!lockMeters.apply(Set.of(meterId)).equals(Set.of(meterId)))
        throw new IllegalArgumentException("Missing meter");
      var current =
          readings
              .find(command.readingId())
              .orElseThrow(() -> new IllegalArgumentException("Unknown reading"));
      if (!current.meterId().equals(meterId)
          || current.revision().revision() != command.expectedRevision())
        throw new CorrectionRefusedException(Reason.STALE_REVISION, null);

      var scope = scopes.recheck(command.scope(), command.expectedScopeToken());
      var replacement =
          new ReadingBatchPolicy.SourceRow(
              new MeterReadingPolicy.Reading(
                  meterId, command.observedAt(), command.value(), current.unit()),
              command.evidenceReference());
      var source =
          sources.read(
              command.readingId(),
              command.expectedRevision(),
              replacement,
              command.rolloverEvidence());
      if (!source.intervals().ready())
        throw new CorrectionRefusedException(Reason.SOURCE_REFUSED, source.intervals().reason());
      var revisionEvidence = revisionEvidence(command, current.revision(), source);
      requireInsideScope(source, command.scope());
      if (!scope.generated().isEmpty() && effect == null)
        throw new CorrectionRefusedException(Reason.FINANCIAL_EFFECT_REQUIRED, null);

      var origin =
          new SourceCorrection(
              UUID.randomUUID(),
              "READING",
              command.readingId(),
              Long.toString(command.expectedRevision()),
              Long.toString(command.expectedRevision() + 1),
              command.evidenceReference(),
              command.reason(),
              command.actor(),
              at);
      insertOrigin.accept(origin);
      correctReading.apply(
          command.readingId(),
          command.expectedRevision(),
          replacement.reading(),
          origin,
          revisionEvidence);
      audit.accept(
          FinanceAudit.byFinanceStaff(
              command.actor(),
              FinanceAudit.READING_CORRECTED,
              FinanceAudit.TARGET_READING,
              command.readingId(),
              FinanceAudit.values(
                  "revision", current.revision().revision(),
                  "observedAt", current.revision().observedAt(),
                  "value", current.revision().value()),
              FinanceAudit.values(
                  "revision", command.expectedRevision() + 1,
                  "observedAt", command.observedAt(),
                  "value", command.value(),
                  "sourceCorrectionId", origin.id(),
                  "evidenceId", command.evidenceReference()),
              command.reason(),
              command.observedAt()));
      if (effect != null) effect.apply(new Admitted(origin, source, scope));

      var outcome =
          new Outcome(
              command.readingId(),
              origin.id(),
              command.expectedRevision(),
              command.expectedRevision() + 1,
              command.observedAt(),
              command.value().toPlainString(),
              at,
              scope.token(),
              source.intervals().consumption().stream()
                  .map(c ->
                      new Interval(
                          c.from(), c.to(), c.quantity().toPlainString(), c.rolloverEvidence()))
                  .toList(),
              scope.results().stream()
                  .map(r ->
                      new AffectedResult(
                          r.key().studentAccountId(),
                          r.key().billingMonth(),
                          r.state().name(),
                          r.resultId(),
                          r.revision(),
                          r.currentRevisionId(),
                          r.originalInvoiceId()))
                  .toList());
      requests.complete(key, writer.writeValueAsString(outcome));
      return outcome;
    });
  }

  /**
   * The evidence the corrected revision itself references. The billing source recognises a full
   * cycle only through a ROLLOVER proof on the closing revision, so when a validated interval with
   * a proof closes at the corrected observation, the revision keeps that proof and the CORRECTION
   * evidence stays on the retained origin. The proof must be either the unchanged one of the
   * current revision (same time and value) or the replacement the command names. A proof that
   * validates an interval this command does not close, or a named replacement left unused, is
   * refused.
   */
  // TRACE: US-S2-F15-002 AC-S2-F15-002-08 AC-S2-F15-002-06
  private static UUID revisionEvidence(
      Command command,
      ReadingReadRepository.Revision current,
      ReadReadingCorrectionSourceHandler.Source source) {
    var at = command.observedAt();
    UUID closing = null;
    for (var c : source.intervals().consumption()) {
      if (c.rolloverEvidence() == null) continue;
      if (c.to().equals(at)) closing = c.rolloverEvidence();
      else if (c.rolloverEvidence().equals(command.rolloverEvidence()))
        // The named replacement validates an interval whose closing revision is not written here.
        throw new CorrectionRefusedException(Reason.ROLLOVER_LINEAGE_UNSUPPORTED, null);
    }
    if (closing == null) {
      if (command.rolloverEvidence() != null)
        throw new CorrectionRefusedException(Reason.ROLLOVER_LINEAGE_UNSUPPORTED, null);
      return command.evidenceReference();
    }
    boolean inherited =
        closing.equals(current.evidenceReference())
            && current.observedAt().equals(at)
            && current.value().compareTo(command.value()) == 0;
    if (!inherited && !closing.equals(command.rolloverEvidence()))
      throw new CorrectionRefusedException(Reason.ROLLOVER_LINEAGE_UNSUPPORTED, null);
    return closing;
  }

  private static void requireInsideScope(
      ReadReadingCorrectionSourceHandler.Source source,
      ReadCorrectionResultScopeHandler.Request scope) {
    if (source.utility() != scope.utility()
        || source.touchedRooms().isEmpty()
        || !scope.roomIds().containsAll(source.touchedRooms()))
      throw new CorrectionRefusedException(Reason.SCOPE_MISMATCH, "ROOM_OR_UTILITY");
    // Half-open intervals: a closing observation at the first instant of a Vietnam month belongs
    // to the previous month, matching RoomUtilityCharge's month window.
    for (var dependency : source.dependencies()) {
      var first = month(dependency.from());
      var last = dependency.point() ? first : month(dependency.to().minus(1, ChronoUnit.MICROS));
      if (first.isBefore(scope.fromMonth()) || !last.isBefore(scope.untilMonthExclusive()))
        throw new CorrectionRefusedException(Reason.SCOPE_MISMATCH, "MONTH");
    }
  }

  private static LocalDate month(Instant instant) {
    return instant.atZone(VIETNAM).toLocalDate().withDayOfMonth(1);
  }

  private static String digest(Command c) {
    var lines = new ArrayList<String>();
    lines.add(c.readingId().toString());
    lines.add(Long.toString(c.expectedRevision()));
    lines.add(c.observedAt().toString());
    lines.add(c.value().stripTrailingZeros().toPlainString());
    lines.add(c.evidenceReference().toString());
    lines.add(c.reason());
    lines.add(c.scope().utility().name());
    lines.add(c.scope().fromMonth().toString());
    lines.add(c.scope().untilMonthExclusive().toString());
    c.scope().roomIds().stream().sorted().forEach(room -> lines.add("room=" + room));
    c.scope().admitted().stream()
        .sorted(
            Comparator.comparing(ReadCorrectionResultScopeHandler.Key::studentAccountId)
                .thenComparing(ReadCorrectionResultScopeHandler.Key::billingMonth))
        .forEach(k -> lines.add("key=" + k.studentAccountId() + "," + k.billingMonth()));
    lines.add(c.expectedScopeToken());
    // Absent for a correction without a replacement proof, so its fingerprint is unchanged.
    if (c.rolloverEvidence() != null) lines.add("rollover=" + c.rolloverEvidence());
    var payload = new StringBuilder("F15-READING-CORRECT:v1");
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
}
