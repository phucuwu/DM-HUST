package vn.edu.hust.dmhust.modules.finance.application.meter;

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
import vn.edu.hust.dmhust.modules.finance.application.metering.ReplacementEvidenceDecoder;
import vn.edu.hust.dmhust.modules.finance.application.port.read.*;
import vn.edu.hust.dmhust.modules.finance.domain.*;
import vn.edu.hust.dmhust.modules.finance.domain.MeterAssignmentPolicy.Assignment;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.*;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.ReadingWriteRepository.AcceptedReading;

/** Internal meter assignment and replacement workflow after fresh caller authorization. */
public final class ManageMeterAssignmentHandler {
  @FunctionalInterface
  private interface InsertAssignment {
    void apply(UUID id, Assignment assignment, UUID evidence, UUID actor, Instant recordedAt);
  }

  @FunctionalInterface
  private interface CloseAssignment {
    void apply(
        UUID id,
        long expectedRevision,
        Assignment previous,
        Instant boundary,
        UUID evidence,
        String reason,
        UUID actor,
        Instant recordedAt);
  }

  public record Outcome(UUID assignmentId, Assignment assignment, UUID evidenceReference) {
    public Outcome {
      Objects.requireNonNull(assignmentId);
      Objects.requireNonNull(assignment);
      Objects.requireNonNull(evidenceReference);
    }
  }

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
  private final MeterReplacementPolicy replacementPolicy;
  private final Function<FinanceRequest, Optional<String>> claim;
  private final BiConsumer<FinanceRequest, String> complete;
  private final InsertAssignment insertAssignment;
  private final CloseAssignment closeAssignment;
  private final Function<Set<UUID>, Set<UUID>> lockMeters;
  private final Function<UUID, Optional<Meter>> findMeter;
  private final MeterAssignmentReadRepository readAssignments;
  private final Function<UUID, Optional<EvidenceRow>> findEvidence;
  private final Function<UUID, Optional<byte[]>> evidenceContent;
  private final ReplacementEvidenceDecoder replacementEvidence;
  private final Function<List<AcceptedReading>, List<UUID>> insertReadings;
  private final ObjectReader outcomeReader;
  private final ObjectReader replacementReader;
  private final ObjectWriter writer;
  private final SourceChangeGuardWriteRepository sourceGuard;

  public ManageMeterAssignmentHandler(
      PlatformTransactionManager manager,
      Clock clock,
      RequestWriteRepository requests,
      MeterAssignmentWriteRepository assignments,
      ObjectMapper json) {
    this(
        manager,
        clock,
        requests,
        assignments,
        null,
        null,
        null,
        null,
        null,
        Objects.requireNonNull(json));
  }

  public ManageMeterAssignmentHandler(
      PlatformTransactionManager manager,
      Clock clock,
      RequestWriteRepository requests,
      MeterAssignmentWriteRepository assignments,
      MeterWriteRepository meterWrites,
      MeterReadRepository meterReads,
      MeterAssignmentReadRepository assignmentReads,
      EvidenceReadRepository evidenceReads,
      ReadingWriteRepository readingWrites,
      ObjectMapper json) {
    this(
        manager,
        clock,
        requests,
        assignments,
        meterWrites,
        meterReads,
        assignmentReads,
        evidenceReads,
        readingWrites,
        null,
        json);
  }

  public ManageMeterAssignmentHandler(
      PlatformTransactionManager manager,
      Clock clock,
      RequestWriteRepository requests,
      MeterAssignmentWriteRepository assignments,
      MeterWriteRepository meterWrites,
      MeterReadRepository meterReads,
      MeterAssignmentReadRepository assignmentReads,
      EvidenceReadRepository evidenceReads,
      ReadingWriteRepository readingWrites,
      SourceChangeGuardWriteRepository sourceGuard,
      ObjectMapper json) {
    transaction = new TransactionTemplate(Objects.requireNonNull(manager));
    transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_MANDATORY);
    this.clock = Objects.requireNonNull(clock);
    this.sourceGuard = sourceGuard;
    replacementPolicy = new MeterReplacementPolicy(clock);
    claim = Objects.requireNonNull(requests)::claim;
    complete = requests::complete;
    insertAssignment = Objects.requireNonNull(assignments)::insert;
    closeAssignment = assignments::close;
    lockMeters = meterWrites == null ? null : meterWrites::lock;
    findMeter = meterReads == null ? null : meterReads::find;
    readAssignments = assignmentReads;
    findEvidence = evidenceReads == null ? null : evidenceReads::find;
    evidenceContent = evidenceReads == null ? null : evidenceReads::content;
    replacementEvidence = new ReplacementEvidenceDecoder(json);
    insertReadings = readingWrites == null ? null : readingWrites::insertAll;
    outcomeReader =
        Objects.requireNonNull(json)
            .readerFor(Outcome.class)
            .with(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .with(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    replacementReader =
        json.readerFor(ReplacementOutcome.class)
            .with(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .with(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    writer = json.writer();
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-01 AC-S2-F15-006-05
  public Outcome assign(UUID actor, UUID requestId, Assignment assignment, UUID evidenceReference) {
    Objects.requireNonNull(actor);
    Objects.requireNonNull(assignment);
    Objects.requireNonNull(evidenceReference);
    if (assignment.from().getNano() % 1000 != 0
        || (assignment.to() != null && assignment.to().getNano() % 1000 != 0))
      throw new IllegalArgumentException("Assignment boundaries must be exact to microseconds");
    var at = clock.instant().truncatedTo(ChronoUnit.MICROS);
    var request =
        new FinanceRequest(
            actor,
            "METER_ASSIGN_V1",
            "meter-assignments",
            requestId,
            digest(
                "F15-METER-ASSIGN:v1",
                assignment.meterId().toString(),
                assignment.roomId().toString(),
                assignment.utility().name(),
                assignment.from().toString(),
                assignment.to() == null ? "null" : assignment.to().toString(),
                evidenceReference.toString()),
            at);
    return transaction.execute(status -> {
      requireCommand();
      requireSourceCapability();
      var previous = claim.apply(request);
      if (previous.isPresent()) {
        Outcome original = Objects.requireNonNull(outcomeReader.readValue(previous.get()));
        if (!original.assignment().equals(assignment)
            || !original.evidenceReference().equals(evidenceReference))
          throw new IllegalStateException("Invalid original assignment response snapshot");
        return original;
      }
      sourceGuard.requireUnprotected(
          Set.of(assignment.meterId()),
          Set.of(
              new SourceChangeGuardWriteRepository.RoomUtility(
                  assignment.roomId(), assignment.utility())));
      var outcome = new Outcome(UUID.randomUUID(), assignment, evidenceReference);
      insertAssignment.apply(outcome.assignmentId(), assignment, evidenceReference, actor, at);
      complete.accept(request, writer.writeValueAsString(outcome));
      return outcome;
    });
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-01 AC-S2-F15-002-06 AC-S2-F15-006-05
  // TRACE: AC-S2-F15-002-01 AC-S2-F15-002-06 AC-S2-F15-002-08
  public ReplacementOutcome replace(
      UUID actor,
      UUID requestId,
      UUID assignmentId,
      long expectedRevision,
      UUID newMeterId,
      Instant boundary,
      BigDecimal oldFinalValue,
      BigDecimal newOpeningValue,
      UUID evidenceReference,
      String reason) {
    if (lockMeters == null
        || findMeter == null
        || readAssignments == null
        || findEvidence == null
        || evidenceContent == null
        || insertReadings == null)
      throw new IllegalStateException("Replacement dependencies are not configured");
    Objects.requireNonNull(actor);
    Objects.requireNonNull(assignmentId);
    Objects.requireNonNull(newMeterId);
    Objects.requireNonNull(boundary);
    Objects.requireNonNull(oldFinalValue);
    Objects.requireNonNull(newOpeningValue);
    Objects.requireNonNull(evidenceReference);
    if (expectedRevision < 1
        || expectedRevision == Long.MAX_VALUE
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
                Long.toString(expectedRevision),
                newMeterId.toString(),
                boundary.toString(),
                oldFinalValue.stripTrailingZeros().toPlainString(),
                newOpeningValue.stripTrailingZeros().toPlainString(),
                evidenceReference.toString(),
                reason),
            at);
    return transaction.execute(status -> {
      requireCommand();
      requireSourceCapability();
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
      var targetMeters = Set.of(oldMeterId, newMeterId);
      if (targetMeters.size() != 2 || !lockMeters.apply(targetMeters).equals(targetMeters))
        throw new IllegalArgumentException("Distinct existing old and new meters required");
      var current =
          readAssignments
              .find(assignmentId)
              .orElseThrow(() -> new IllegalStateException("Meter assignment disappeared"));
      if (current.revision().revision() != expectedRevision
          || !current.revision().assignment().meterId().equals(oldMeterId))
        throw new IllegalArgumentException("Stale meter assignment revision");
      sourceGuard.requireUnprotected(
          targetMeters,
          Set.of(
              new SourceChangeGuardWriteRepository.RoomUtility(
                  current.revision().assignment().roomId(),
                  current.revision().assignment().utility())));
      var oldMeter =
          findMeter
              .apply(oldMeterId)
              .orElseThrow(() -> new IllegalStateException("Missing locked old meter"));
      var newMeter =
          findMeter
              .apply(newMeterId)
              .orElseThrow(() -> new IllegalStateException("Missing locked new meter"));
      var evidence = findEvidence.apply(evidenceReference);
      boolean verified = false;
      if (evidence.isPresent()
          && evidence.get().kind() == FinanceEvidence.Kind.REPLACEMENT
          && !evidence.get().createdAt().isAfter(at)) {
        var bytes = evidenceContent.apply(evidenceReference);
        if (bytes.isPresent() && bytes.get().length == evidence.get().sizeBytes()) {
          var retained =
              FinanceEvidence.create(
                  evidenceReference,
                  evidence.get().kind(),
                  evidence.get().mediaType(),
                  bytes.get(),
                  evidence.get().actorId(),
                  evidence.get().createdAt());
          if (MessageDigest.isEqual(
              retained.sha256().getBytes(StandardCharsets.US_ASCII),
              evidence.get().sha256().getBytes(StandardCharsets.US_ASCII))) {
            var proof = replacementEvidence.decode(retained);
            verified =
                proof.isPresent()
                    && proof.get().oldMeterId().equals(oldMeterId)
                    && proof.get().newMeterId().equals(newMeterId)
                    && proof.get().boundary().equals(boundary)
                    && proof.get().oldFinal().compareTo(oldFinalValue) == 0
                    && proof.get().newOpening().compareTo(newOpeningValue) == 0
                    && proof.get().oldUnit().equals(oldMeter.unit())
                    && proof.get().newUnit().equals(newMeter.unit())
                    && proof.get().reason().equals(reason);
          }
        }
      }
      var oldFinal =
          new MeterReadingPolicy.Reading(oldMeter.id(), boundary, oldFinalValue, oldMeter.unit());
      var newOpening =
          new MeterReadingPolicy.Reading(newMeter.id(), boundary, newOpeningValue, newMeter.unit());
      var remaining =
          readAssignments.remainingForReplacement(
              current.revision().assignment().roomId(), targetMeters, assignmentId);
      var validated =
          replacementPolicy.validate(
              current.revision().assignment(),
              oldMeter,
              newMeter,
              boundary,
              oldFinal,
              newOpening,
              remaining,
              verified);
      closeAssignment.apply(
          assignmentId,
          expectedRevision,
          current.revision().assignment(),
          boundary,
          evidenceReference,
          reason,
          actor,
          at);
      var openedId = UUID.randomUUID();
      insertAssignment.apply(openedId, validated.opened(), evidenceReference, actor, at);
      var readingIds =
          insertReadings.apply(
              List.of(
                  new AcceptedReading(oldFinal, evidenceReference, actor, at),
                  new AcceptedReading(newOpening, evidenceReference, actor, at)));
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

  private void requireSourceCapability() {
    if (sourceGuard == null)
      throw new SourceCorrectionConflict("Missing protected-basis capability for source mutation");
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
