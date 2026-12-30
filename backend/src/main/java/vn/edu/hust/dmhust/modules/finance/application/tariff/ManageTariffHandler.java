package vn.edu.hust.dmhust.modules.finance.application.tariff;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.*;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.*;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.*;
import vn.edu.hust.dmhust.modules.finance.application.audit.FinanceAudit;
import vn.edu.hust.dmhust.modules.finance.application.port.read.*;
import vn.edu.hust.dmhust.modules.finance.domain.*;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.*;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;

/** Finance-internal future tariff command, entered only after fresh caller authorization. */
public final class ManageTariffHandler {
  @FunctionalInterface
  private interface InsertTariff {
    void apply(UUID id, UtilityTariff.Rate rate, UUID actor, Instant at);
  }

  @FunctionalInterface
  private interface AmendTariff {
    void apply(
        UUID id, UtilityTariff.Rate previous, UtilityTariff.Rate next, SourceCorrection origin);
  }

  public record Outcome(UUID tariffId, UtilityTariff.Rate rate) {
    public Outcome {
      Objects.requireNonNull(tariffId);
      Objects.requireNonNull(rate);
    }
  }

  private final TransactionTemplate transaction;
  private final Clock clock;
  private final ZoneId zone;
  private final UtilityTariff policy;
  private final Function<FinanceRequest, Optional<String>> claim;
  private final BiConsumer<FinanceRequest, String> complete;
  private final MeterAssignmentReadRepository assignments;
  private final Function<Set<UUID>, Set<UUID>> lockMeters;
  private final TariffReadRepository tariffs;
  private final TariffProtectedBasisRepository protectedBasis;
  private final InsertTariff insertTariff;
  private final AmendTariff amendTariff;
  private final Consumer<SourceCorrection> insertOrigin;
  private final Consumer<AuditEntry> audit;
  private final ObjectReader reader;
  private final ObjectWriter writer;

  public ManageTariffHandler(
      PlatformTransactionManager manager,
      Clock clock,
      ZoneId zone,
      RequestWriteRepository requests,
      MeterAssignmentReadRepository assignments,
      MeterWriteRepository meters,
      TariffReadRepository tariffs,
      TariffProtectedBasisRepository protectedBasis,
      TariffWriteRepository writes,
      SourceCorrectionWriteRepository origins,
      ObjectMapper json,
      Consumer<AuditEntry> audit) {
    transaction = new TransactionTemplate(Objects.requireNonNull(manager));
    transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_MANDATORY);
    this.clock = Objects.requireNonNull(clock);
    this.zone = Objects.requireNonNull(zone);
    policy = new UtilityTariff(clock, zone);
    claim = Objects.requireNonNull(requests)::claim;
    complete = requests::complete;
    this.assignments = Objects.requireNonNull(assignments);
    lockMeters = Objects.requireNonNull(meters)::lock;
    this.tariffs = Objects.requireNonNull(tariffs);
    this.protectedBasis = Objects.requireNonNull(protectedBasis);
    insertTariff = Objects.requireNonNull(writes)::insert;
    amendTariff = writes::amend;
    insertOrigin = Objects.requireNonNull(origins)::insert;
    this.audit = Objects.requireNonNull(audit);
    reader =
        Objects.requireNonNull(json)
            .readerFor(Outcome.class)
            .with(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .with(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    writer = json.writer();
  }

  // TRACE: US-S2-F15-003 AC-S2-F15-003-01 AC-S2-F15-003-02
  // TRACE: US-S2-F15-010 AC-S2-F15-010-01
  public Outcome schedule(
      UUID actor,
      UUID requestId,
      UUID assignmentId,
      String expectedAssignmentRevision,
      Meter.Utility utility,
      LocalDate effectiveMonth,
      BigDecimal price) {
    Objects.requireNonNull(assignmentId);
    Objects.requireNonNull(utility);
    Objects.requireNonNull(effectiveMonth);
    if (Objects.requireNonNull(expectedAssignmentRevision).isBlank()
        || expectedAssignmentRevision.codePointCount(0, expectedAssignmentRevision.length()) > 128)
      throw new IllegalArgumentException("Missing assignment revision");
    var draft =
        new UtilityTariff.Rate(
            assignmentId, utility, effectiveMonth, UtilityTariff.validatePrice(price), 1, false);
    var at = now();
    var key =
        request(
            actor,
            requestId,
            "TARIFF_SCHEDULE_V1",
            assignmentId.toString(),
            digest(
                assignmentId.toString(),
                expectedAssignmentRevision,
                utility.name(),
                effectiveMonth.toString(),
                decimal(price)),
            at);
    return transaction.execute(status -> {
      requireCommand();
      var replay = claim.apply(key);
      if (replay.isPresent()) {
        var original = decode(replay.get());
        if (!sameRate(original.rate(), draft))
          throw new IllegalStateException("Invalid original tariff schedule response");
        return original;
      }
      var first =
          assignments
              .find(assignmentId)
              .orElseThrow(() -> new IllegalArgumentException("Unknown assignment"));
      var meter = first.revision().assignment().meterId();
      if (!lockMeters.apply(Set.of(meter)).equals(Set.of(meter)))
        throw new IllegalStateException("Missing source meter");
      var current =
          assignments
              .find(assignmentId)
              .orElseThrow(() -> new IllegalStateException("Assignment changed"));
      if (!current.revision().id().toString().equals(expectedAssignmentRevision)
          || current.revision().assignment().utility() != utility
          || !current.revision().assignment().meterId().equals(meter))
        throw new IllegalArgumentException("Stale assignment or mismatched utility");
      var createdOn = current.revision().assignment().from().atZone(zone).toLocalDate();
      policy.validateSchedule(
          effectiveMonth, createdOn, true, protectedBasis.hasRecordedResultFrom(effectiveMonth));
      var outcome = new Outcome(UUID.randomUUID(), draft);
      insertTariff.apply(outcome.tariffId(), draft, actor, at);
      audit.accept(
          FinanceAudit.byFinanceStaff(
              actor,
              FinanceAudit.TARIFF_SCHEDULED,
              FinanceAudit.TARGET_TARIFF,
              outcome.tariffId(),
              Map.of(),
              FinanceAudit.values(
                  "assignmentId", assignmentId,
                  "utility", utility.name(),
                  "effectiveMonth", effectiveMonth,
                  "unitPrice", draft.price(),
                  "revision", draft.revision()),
              null,
              FinanceAudit.monthStart(effectiveMonth)));
      complete.accept(key, writer.writeValueAsString(outcome));
      return outcome;
    });
  }

  // TRACE: US-S2-F15-003 AC-S2-F15-003-01 AC-S2-F15-003-02
  // TRACE: US-S2-F15-010 AC-S2-F15-010-01
  public Outcome amendFuture(
      UUID actor,
      UUID requestId,
      UUID tariffId,
      long expectedRevision,
      UUID sourceCorrectionId,
      boolean cancel,
      BigDecimal replacementPrice,
      UUID evidenceReference,
      String reason) {
    Objects.requireNonNull(tariffId);
    Objects.requireNonNull(sourceCorrectionId);
    Objects.requireNonNull(evidenceReference);
    if (expectedRevision < 1 || expectedRevision == Long.MAX_VALUE)
      throw new IllegalArgumentException("Invalid expected tariff revision");
    if (cancel != (replacementPrice == null))
      throw new IllegalArgumentException("Ambiguous tariff action");
    if (reason == null || reason.isBlank() || reason.codePointCount(0, reason.length()) > 1000)
      throw new IllegalArgumentException("Invalid amendment reason");
    if (!cancel) UtilityTariff.validatePrice(replacementPrice);
    var at = now();
    var key =
        request(
            actor,
            requestId,
            "TARIFF_AMEND_FUTURE_V1",
            tariffId.toString(),
            digest(
                tariffId.toString(),
                Long.toString(expectedRevision),
                sourceCorrectionId.toString(),
                Boolean.toString(cancel),
                cancel ? "null" : decimal(replacementPrice),
                evidenceReference.toString(),
                reason),
            at);
    return transaction.execute(status -> {
      requireCommand();
      var replay = claim.apply(key);
      if (replay.isPresent()) {
        var original = decode(replay.get());
        if (!original.tariffId().equals(tariffId)
            || original.rate().revision() != expectedRevision + 1
            || original.rate().cancelled() != cancel
            || (!cancel && original.rate().price().compareTo(replacementPrice) != 0))
          throw new IllegalStateException("Invalid original tariff amendment response");
        return original;
      }
      var initial =
          tariffs.find(tariffId).orElseThrow(() -> new IllegalArgumentException("Unknown tariff"));
      var initialAssignment =
          assignments
              .find(initial.assignmentId())
              .orElseThrow(() -> new IllegalStateException("Missing tariff assignment"));
      var meter = initialAssignment.revision().assignment().meterId();
      if (!lockMeters.apply(Set.of(meter)).equals(Set.of(meter)))
        throw new IllegalStateException("Missing tariff source meter");
      var current =
          tariffs
              .find(tariffId)
              .orElseThrow(() -> new IllegalStateException("Tariff disappeared during admission"));
      var assignment =
          assignments
              .find(current.assignmentId())
              .orElseThrow(() -> new IllegalStateException("Missing locked tariff assignment"));
      if (!initial.assignmentId().equals(current.assignmentId())
          || !assignment.revision().assignment().meterId().equals(meter)
          || assignment.revision().assignment().utility() != current.utility())
        throw new IllegalStateException("Tariff source identity changed during admission");
      var admittedAt = now();
      if (admittedAt.isBefore(at))
        throw new IllegalStateException("Clock regressed during admission");
      if (current.revision() != expectedRevision)
        throw new IllegalArgumentException("Stale tariff revision");
      var used = protectedBasis.hasRecordedResultFrom(current.effectiveMonth());
      var next = policy.amendFuture(current, expectedRevision, replacementPrice, cancel, used);
      var origin =
          new SourceCorrection(
              sourceCorrectionId,
              "TARIFF",
              tariffId,
              Long.toString(expectedRevision),
              Long.toString(next.revision()),
              evidenceReference,
              reason,
              actor,
              admittedAt);
      insertOrigin.accept(origin);
      amendTariff.apply(tariffId, current, next, origin);
      audit.accept(
          FinanceAudit.byFinanceStaff(
              actor,
              cancel ? FinanceAudit.TARIFF_CANCELLED : FinanceAudit.TARIFF_AMENDED,
              FinanceAudit.TARGET_TARIFF,
              tariffId,
              FinanceAudit.values("unitPrice", current.price(), "revision", current.revision()),
              cancel
                  ? FinanceAudit.values(
                      "cancelled",
                      true,
                      "revision",
                      next.revision(),
                      "correctionOriginId",
                      origin.id(),
                      "evidenceId",
                      evidenceReference)
                  : FinanceAudit.values(
                      "unitPrice", next.price(),
                      "revision", next.revision(),
                      "correctionOriginId", origin.id(),
                      "evidenceId", evidenceReference),
              reason,
              FinanceAudit.monthStart(current.effectiveMonth())));
      var outcome = new Outcome(tariffId, next);
      complete.accept(key, writer.writeValueAsString(outcome));
      return outcome;
    });
  }

  private Outcome decode(String json) {
    return Objects.requireNonNull(reader.readValue(json));
  }

  private FinanceRequest request(
      UUID actor, UUID id, String operation, String resource, String hash, Instant at) {
    return new FinanceRequest(actor, operation, resource, id, hash, at);
  }

  private Instant now() {
    return clock.instant().truncatedTo(ChronoUnit.MICROS);
  }

  private void requireCommand() {
    if (!TransactionSynchronizationManager.isActualTransactionActive()
        || TransactionSynchronizationManager.isCurrentTransactionReadOnly())
      throw new IllegalStateException(
          "Tariff command requires an authorized caller write transaction");
  }

  private static String decimal(BigDecimal value) {
    return value.stripTrailingZeros().toPlainString();
  }

  private static boolean sameRate(UtilityTariff.Rate left, UtilityTariff.Rate right) {
    return left.assignmentId().equals(right.assignmentId())
        && left.utility() == right.utility()
        && left.effectiveMonth().equals(right.effectiveMonth())
        && left.price().compareTo(right.price()) == 0
        && left.revision() == right.revision()
        && left.cancelled() == right.cancelled();
  }

  private static String digest(String... values) {
    var payload = new StringBuilder("F15-TARIFF:v1");
    for (var value : values) payload.append('\n').append(value.length()).append(':').append(value);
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
