package vn.edu.hust.dmhust.modules.finance.application.meter;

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
import vn.edu.hust.dmhust.modules.finance.application.metering.ReplacementEvidenceDecoder;
import vn.edu.hust.dmhust.modules.finance.application.port.read.*;
import vn.edu.hust.dmhust.modules.finance.domain.*;
import vn.edu.hust.dmhust.modules.finance.domain.MeterAssignmentPolicy.Assignment;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.*;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.ReadingWriteRepository.AcceptedReading;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;

/** Internal replacement only; caller holds fresh authorization locks for the whole transaction. */
public final class ManageMeterReplacementHandler {
  public record ReplacementOutcome(
      UUID closedAssignmentId,
      Assignment closedAssignment,
      UUID openedAssignmentId,
      Assignment openedAssignment,
      UUID oldFinalReadingId,
      UUID newOpeningReadingId,
      UUID evidenceReference) {
    public ReplacementOutcome {
      Objects.requireNonNull(closedAssignmentId);
      Objects.requireNonNull(closedAssignment);
      Objects.requireNonNull(openedAssignmentId);
      Objects.requireNonNull(openedAssignment);
      Objects.requireNonNull(oldFinalReadingId);
      Objects.requireNonNull(newOpeningReadingId);
      Objects.requireNonNull(evidenceReference);
    }
  }

  private final TransactionTemplate transaction;
  private final Clock clock;
  private final ZoneId zone;
  private final Function<FinanceRequest, Optional<String>> claim;
  private final BiConsumer<FinanceRequest, String> complete;

  @FunctionalInterface
  private interface CloseAssignment {
    void apply(
        UUID id,
        long revision,
        Assignment previous,
        Instant boundary,
        UUID evidence,
        String reason,
        UUID actor,
        Instant at);
  }

  @FunctionalInterface
  private interface InsertAssignment {
    void apply(UUID id, Assignment assignment, UUID evidence, UUID actor, Instant at);
  }

  private final CloseAssignment closeAssignment;
  private final InsertAssignment insertAssignment;
  private final Function<Set<UUID>, Set<UUID>> lockMeters;
  private final Function<UUID, Optional<Meter>> findMeter;
  private final MeterAssignmentReadRepository readAssignments;
  private final MeterReplacementReadRepository protection;
  private final Function<UUID, Optional<EvidenceRow>> findEvidence;
  private final Function<UUID, Optional<byte[]>> evidenceContent;
  private final ReplacementEvidenceDecoder replacementEvidence;
  private final Function<List<ReadingBatchPolicy.SourceRow>, ReadingBatchPolicy.Snapshot> snapshot;
  private final Function<List<AcceptedReading>, List<UUID>> insertReadings;
  private final ObjectReader replacementReader;
  private final Consumer<AuditEntry> audit;
  private final ObjectWriter writer;

  public ManageMeterReplacementHandler(
      PlatformTransactionManager manager,
      Clock clock,
      ZoneId zone,
      RequestWriteRepository requests,
      MeterAssignmentWriteRepository assignments,
      MeterWriteRepository meterWrites,
      MeterReadRepository meters,
      MeterAssignmentReadRepository current,
      MeterReplacementReadRepository protection,
      EvidenceReadRepository evidence,
      ReadingSnapshotReadRepository snapshots,
      ReadingWriteRepository readings,
      ObjectMapper json,
      Consumer<AuditEntry> audit) {
    transaction = new TransactionTemplate(Objects.requireNonNull(manager));
    transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_MANDATORY);
    this.clock = Objects.requireNonNull(clock);
    this.zone = Objects.requireNonNull(zone);
    claim = Objects.requireNonNull(requests)::claim;
    complete = requests::complete;
    closeAssignment = Objects.requireNonNull(assignments)::close;
    insertAssignment = assignments::insert;
    lockMeters = Objects.requireNonNull(meterWrites)::lock;
    findMeter = Objects.requireNonNull(meters)::find;
    readAssignments = Objects.requireNonNull(current);
    this.protection = Objects.requireNonNull(protection);
    findEvidence = Objects.requireNonNull(evidence)::find;
    evidenceContent = evidence::content;
    snapshot = Objects.requireNonNull(snapshots)::readFor;
    insertReadings = Objects.requireNonNull(readings)::insertAll;
    this.audit = Objects.requireNonNull(audit);
    replacementEvidence = new ReplacementEvidenceDecoder(Objects.requireNonNull(json));
    replacementReader =
        json.readerFor(ReplacementOutcome.class)
            .with(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .with(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    writer = json.writer();
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-01 AC-S2-F15-002-06 AC-S2-F15-006-05
  // TRACE: US-S2-F15-010 AC-S2-F15-010-01
  public ReplacementOutcome replace(
      UUID actor,
      UUID requestId,
      UUID assignmentId,
      String expectedRevision,
      UUID newMeterId,
      Instant boundary,
      UUID evidenceReference,
      String reason) {
    requireCommand();
    Objects.requireNonNull(actor);
    Objects.requireNonNull(assignmentId);
    Objects.requireNonNull(newMeterId);
    Objects.requireNonNull(boundary);
    Objects.requireNonNull(evidenceReference);
    if (expectedRevision == null
        || expectedRevision.isBlank()
        || boundary.getNano() % 1000 != 0
        || reason == null
        || reason.isBlank()
        || reason.codePointCount(0, reason.length()) > 1000)
      throw new IllegalArgumentException("Invalid meter replacement input");
    var at = clock.instant().truncatedTo(ChronoUnit.MICROS);
    var request =
        new FinanceRequest(
            actor,
            "METER_REPLACE_V1",
            assignmentId.toString(),
            requestId,
            digest(
                "F15-METER-REPLACE:v1",
                assignmentId.toString(),
                expectedRevision,
                newMeterId.toString(),
                boundary.toString(),
                evidenceReference.toString(),
                reason),
            at);
    return transaction.execute(status -> {
      requireCommand();
      var previous = claim.apply(request);
      if (previous.isPresent()) {
        ReplacementOutcome original =
            Objects.requireNonNull(replacementReader.readValue(previous.get()));
        if (!original.closedAssignmentId().equals(assignmentId)
            || !original.openedAssignment().meterId().equals(newMeterId)
            || !original.openedAssignment().from().equals(boundary)
            || !original.evidenceReference().equals(evidenceReference))
          throw new IllegalStateException("Invalid original replacement response snapshot");
        return original;
      }
      var initial =
          readAssignments
              .find(assignmentId)
              .orElseThrow(() -> new IllegalArgumentException("Unknown meter assignment"));
      var oldMeterId = initial.revision().assignment().meterId();
      if (oldMeterId.equals(newMeterId))
        throw new IllegalArgumentException("Distinct meters required");
      var targetMeters = Set.of(oldMeterId, newMeterId);
      if (targetMeters.size() != 2 || !lockMeters.apply(targetMeters).equals(targetMeters))
        throw new IllegalArgumentException("Distinct existing old and new meters required");
      var current =
          readAssignments
              .find(assignmentId)
              .orElseThrow(() -> new IllegalStateException("Meter assignment disappeared"));
      if (!current.revision().id().toString().equals(expectedRevision)
          || !current.revision().assignment().meterId().equals(oldMeterId))
        throw new IllegalArgumentException("Stale meter assignment revision");
      var oldMeter =
          findMeter
              .apply(oldMeterId)
              .orElseThrow(() -> new IllegalStateException("Missing locked old meter"));
      var newMeter =
          findMeter
              .apply(newMeterId)
              .orElseThrow(() -> new IllegalStateException("Missing locked new meter"));
      var admittedAt = clock.instant().truncatedTo(ChronoUnit.MICROS);
      if (admittedAt.isBefore(at))
        throw new IllegalStateException("Clock regressed during admission");
      var evidence = findEvidence.apply(evidenceReference).orElseThrow(NoSuchElementException::new);
      if (evidence.kind() != FinanceEvidence.Kind.REPLACEMENT
          || evidence.createdAt().isAfter(admittedAt))
        throw new IllegalArgumentException("Invalid replacement evidence purpose or time");
      var bytes = evidenceContent.apply(evidenceReference).orElseThrow(NoSuchElementException::new);
      var retained =
          FinanceEvidence.create(
              evidenceReference,
              evidence.kind(),
              evidence.mediaType(),
              bytes,
              evidence.actorId(),
              evidence.createdAt());
      if (bytes.length != evidence.sizeBytes()
          || !MessageDigest.isEqual(
              retained.sha256().getBytes(StandardCharsets.US_ASCII),
              evidence.sha256().getBytes(StandardCharsets.US_ASCII)))
        throw new IllegalStateException("Corrupt retained replacement evidence");
      var proof =
          replacementEvidence
              .decode(retained)
              .orElseThrow(() -> new IllegalArgumentException("Invalid replacement observations"));
      if (!proof.oldMeterId().equals(oldMeterId)
          || !proof.newMeterId().equals(newMeterId)
          || !proof.boundary().equals(boundary)
          || !proof.oldUnit().equals(oldMeter.unit())
          || !proof.newUnit().equals(newMeter.unit())
          || !proof.reason().equals(reason))
        throw new IllegalArgumentException("Replacement evidence does not match command");
      var oldFinalValue = proof.oldFinal();
      var newOpeningValue = proof.newOpening();
      var oldFinal =
          new MeterReadingPolicy.Reading(oldMeter.id(), boundary, oldFinalValue, oldMeter.unit());
      var newOpening =
          new MeterReadingPolicy.Reading(newMeter.id(), boundary, newOpeningValue, newMeter.unit());
      var remaining =
          protection.remaining(
              current.revision().assignment().roomId(), targetMeters, assignmentId);
      var validated =
          new MeterReplacementPolicy(Clock.fixed(admittedAt, zone))
              .validate(
                  current.revision().assignment(),
                  oldMeter,
                  newMeter,
                  boundary,
                  oldFinal,
                  newOpening,
                  remaining,
                  true);
      var fromMonth = YearMonth.from(boundary.atZone(zone)).atDay(1);
      var end = current.revision().assignment().to();
      LocalDate until = null;
      if (end != null) {
        var local = end.atZone(zone);
        until = YearMonth.from(local).atDay(1);
        if (!end.equals(until.atStartOfDay(zone).toInstant())) until = until.plusMonths(1);
      }
      if (protection.hasProtectedBasis(
          validated.closed().roomId(), oldMeter.utility(), fromMonth, until))
        throw new IllegalStateException(
            "Replacement affects finalized charges; linked correction required");
      closeAssignment.apply(
          assignmentId,
          current.revision().revision(),
          current.revision().assignment(),
          boundary,
          evidenceReference,
          reason,
          actor,
          admittedAt);
      var openedId = UUID.randomUUID();
      insertAssignment.apply(openedId, validated.opened(), evidenceReference, actor, admittedAt);
      var source =
          List.of(
              new ReadingBatchPolicy.SourceRow(oldFinal, evidenceReference),
              new ReadingBatchPolicy.SourceRow(newOpening, evidenceReference));
      var checked =
          new ReadingBatchPolicy(Clock.fixed(admittedAt, zone))
              .validate(source, snapshot.apply(source));
      if (!checked.ready())
        throw new IllegalArgumentException(
            "Replacement observations conflict with actual reading history");
      var readingIds =
          insertReadings.apply(
              List.of(
                  new AcceptedReading(oldFinal, evidenceReference, actor, admittedAt),
                  new AcceptedReading(newOpening, evidenceReference, actor, admittedAt)));
      if (readingIds.size() != 2)
        throw new IllegalStateException("Incomplete boundary reading persistence");
      var outcome =
          new ReplacementOutcome(
              assignmentId,
              validated.closed(),
              openedId,
              validated.opened(),
              readingIds.get(0),
              readingIds.get(1),
              evidenceReference);
      audit.accept(
          FinanceAudit.byFinanceStaff(
              actor,
              FinanceAudit.METER_REPLACED,
              FinanceAudit.TARGET_METER,
              oldMeterId,
              FinanceAudit.values(
                  "assignmentId",
                  assignmentId,
                  "assignmentRevision",
                  expectedRevision,
                  "from",
                  current.revision().assignment().from(),
                  "to",
                  current.revision().assignment().to()),
              FinanceAudit.values(
                  "closedAssignmentId", assignmentId,
                  "openedAssignmentId", openedId,
                  "newMeterId", newMeterId,
                  "boundary", boundary,
                  "oldFinalReading", oldFinalValue,
                  "newOpeningReading", newOpeningValue,
                  "oldFinalReadingId", outcome.oldFinalReadingId(),
                  "newOpeningReadingId", outcome.newOpeningReadingId(),
                  "evidenceId", evidenceReference),
              reason,
              boundary));
      complete.accept(request, writer.writeValueAsString(outcome));
      return outcome;
    });
  }

  private static void requireCommand() {
    if (!TransactionSynchronizationManager.isActualTransactionActive()
        || TransactionSynchronizationManager.isCurrentTransactionReadOnly())
      throw new IllegalStateException(
          "Assignment command requires an authorized caller write transaction");
  }

  private static String digest(String prefix, String... values) {
    var payload = new StringBuilder(prefix);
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
