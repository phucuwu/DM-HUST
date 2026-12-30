package vn.edu.hust.dmhust.modules.finance.application.meter;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.*;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.*;
import vn.edu.hust.dmhust.modules.finance.application.audit.FinanceAudit;
import vn.edu.hust.dmhust.modules.finance.application.port.read.*;
import vn.edu.hust.dmhust.modules.finance.domain.*;
import vn.edu.hust.dmhust.modules.finance.domain.MeterAssignmentPolicy.Assignment;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.*;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;

/** Internal command; the caller must hold fresh actor authorization in its write transaction. */
public final class ManageMeterAssignmentHandler {
  public record Outcome(UUID assignmentId, Assignment assignment, UUID evidenceReference) {
    public Outcome {
      Objects.requireNonNull(assignmentId);
      Objects.requireNonNull(assignment);
      Objects.requireNonNull(evidenceReference);
    }
  }

  private final TransactionTemplate transaction;
  private final Clock clock;
  private final RequestWriteRepository requests;

  @FunctionalInterface
  private interface InsertAssignment {
    void apply(UUID id, Assignment assignment, UUID evidence, UUID actor, java.time.Instant at);
  }

  private final InsertAssignment insertAssignment;
  private final java.util.function.Consumer<AuditEntry> audit;
  private final ObjectReader reader;
  private final ObjectWriter writer;

  public ManageMeterAssignmentHandler(
      PlatformTransactionManager manager,
      Clock clock,
      RequestWriteRepository requests,
      MeterAssignmentWriteRepository assignments,
      ObjectMapper json,
      java.util.function.Consumer<AuditEntry> audit) {
    transaction = new TransactionTemplate(Objects.requireNonNull(manager));
    transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_MANDATORY);
    this.clock = Objects.requireNonNull(clock);
    this.requests = Objects.requireNonNull(requests);
    insertAssignment = Objects.requireNonNull(assignments)::insert;
    this.audit = Objects.requireNonNull(audit);
    reader =
        Objects.requireNonNull(json)
            .readerFor(Outcome.class)
            .with(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .with(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    writer = json.writer();
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-01 AC-S2-F15-006-05
  public Outcome assign(UUID actor, UUID requestId, Assignment assignment, UUID evidenceReference) {
    return assign(actor, requestId, assignment, evidenceReference, null, null, null, null);
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-01 AC-S2-F15-006-05
  public Outcome assignVerified(
      UUID actor,
      UUID requestId,
      Assignment assignment,
      UUID evidenceReference,
      String expectedRevision,
      MeterWriteRepository meters,
      MeterReadRepository meterReads,
      EvidenceReadRepository evidenceReads) {
    Objects.requireNonNull(expectedRevision);
    Objects.requireNonNull(meters);
    Objects.requireNonNull(meterReads);
    Objects.requireNonNull(evidenceReads);
    if (!expectedRevision.matches("0|[1-9][0-9]{0,18}"))
      throw new IllegalArgumentException("Invalid expected meter revision");
    return assign(
        actor,
        requestId,
        assignment,
        evidenceReference,
        expectedRevision,
        meters,
        meterReads,
        evidenceReads);
  }

  // TRACE: US-S2-F15-010 AC-S2-F15-010-01
  private Outcome assign(
      UUID actor,
      UUID requestId,
      Assignment assignment,
      UUID evidenceReference,
      String expectedRevision,
      MeterWriteRepository meters,
      MeterReadRepository meterReads,
      EvidenceReadRepository evidenceReads) {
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
            expectedRevision == null ? "METER_ASSIGN_V1" : "METER_ASSIGN_VERIFIED_V1",
            "meter-assignments",
            requestId,
            digest(assignment, evidenceReference, expectedRevision),
            at);
    return transaction.execute(status -> {
      if (!TransactionSynchronizationManager.isActualTransactionActive()
          || TransactionSynchronizationManager.isCurrentTransactionReadOnly())
        throw new IllegalStateException(
            "Assignment requires an authorized caller write transaction");
      var previous = requests.claim(request);
      if (previous.isPresent()) {
        Outcome original = Objects.requireNonNull(reader.readValue(previous.get()));
        if (!original.assignment().equals(assignment)
            || !original.evidenceReference().equals(evidenceReference))
          throw new IllegalStateException("Invalid original assignment response snapshot");
        return original;
      }
      var recordedAt = at;
      if (expectedRevision != null) {
        var targets = Set.of(assignment.meterId());
        if (!meters.lock(targets).equals(targets))
          throw new IllegalArgumentException("Unknown meter");
        var source =
            meterReads
                .findSnapshot(assignment.meterId())
                .orElseThrow(() -> new IllegalStateException("Missing locked meter"));
        if (!Long.toString(source.revision()).equals(expectedRevision)
            || source.meter().utility() != assignment.utility())
          throw new IllegalArgumentException("Stale meter revision or mismatched utility");
        var admittedAt = clock.instant().truncatedTo(ChronoUnit.MICROS);
        if (admittedAt.isBefore(at))
          throw new IllegalStateException("Clock regressed during assignment");
        recordedAt = admittedAt;
        var proof =
            evidenceReads
                .find(evidenceReference)
                .orElseThrow(() -> new IllegalArgumentException("Unknown assignment evidence"));
        if (proof.kind() != FinanceEvidence.Kind.REPLACEMENT
            || proof.createdAt().isAfter(admittedAt))
          throw new IllegalArgumentException("Invalid assignment evidence purpose or time");
        var content =
            evidenceReads
                .content(evidenceReference)
                .orElseThrow(
                    () -> new IllegalStateException("Missing retained assignment evidence"));
        var retained =
            FinanceEvidence.create(
                evidenceReference,
                proof.kind(),
                proof.mediaType(),
                content,
                proof.actorId(),
                proof.createdAt());
        if (content.length != proof.sizeBytes()
            || !MessageDigest.isEqual(
                retained.sha256().getBytes(StandardCharsets.US_ASCII),
                proof.sha256().getBytes(StandardCharsets.US_ASCII)))
          throw new IllegalStateException("Corrupt retained assignment evidence");
      }
      var outcome = new Outcome(UUID.randomUUID(), assignment, evidenceReference);
      insertAssignment.apply(
          outcome.assignmentId(), assignment, evidenceReference, actor, recordedAt);
      audit.accept(
          FinanceAudit.byFinanceStaff(
              actor,
              FinanceAudit.METER_ASSIGNED,
              FinanceAudit.TARGET_METER,
              assignment.meterId(),
              java.util.Map.of(),
              FinanceAudit.values(
                  "assignmentId", outcome.assignmentId(),
                  "roomId", assignment.roomId(),
                  "utility", assignment.utility().name(),
                  "from", assignment.from(),
                  "to", assignment.to(),
                  "evidenceId", evidenceReference),
              null,
              assignment.from()));
      requests.complete(request, writer.writeValueAsString(outcome));
      return outcome;
    });
  }

  private static String digest(Assignment a, UUID evidence, String expectedRevision) {
    String payload =
        "F15-METER-ASSIGN:v1\n"
            + a.meterId()
            + "\n"
            + a.roomId()
            + "\n"
            + a.utility().name()
            + "\n"
            + a.from().toString()
            + "\n"
            + (a.to() == null ? "null" : a.to().toString())
            + "\n"
            + evidence
            + (expectedRevision == null ? "" : "\nrevision:" + expectedRevision);
    try {
      return HexFormat.of()
          .formatHex(
              MessageDigest.getInstance("SHA-256")
                  .digest(payload.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException error) {
      throw new IllegalStateException("SHA-256 unavailable", error);
    }
  }
}
