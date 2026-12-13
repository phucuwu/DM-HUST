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
import vn.edu.hust.dmhust.modules.finance.domain.*;
import vn.edu.hust.dmhust.modules.finance.domain.MeterAssignmentPolicy.Assignment;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.*;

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
  private final ObjectReader reader;
  private final ObjectWriter writer;

  public ManageMeterAssignmentHandler(
      PlatformTransactionManager manager,
      Clock clock,
      RequestWriteRepository requests,
      MeterAssignmentWriteRepository assignments,
      ObjectMapper json) {
    transaction = new TransactionTemplate(Objects.requireNonNull(manager));
    transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_MANDATORY);
    this.clock = Objects.requireNonNull(clock);
    this.requests = Objects.requireNonNull(requests);
    insertAssignment = Objects.requireNonNull(assignments)::insert;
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
            digest(assignment, evidenceReference),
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
      var outcome = new Outcome(UUID.randomUUID(), assignment, evidenceReference);
      insertAssignment.apply(outcome.assignmentId(), assignment, evidenceReference, actor, at);
      requests.complete(request, writer.writeValueAsString(outcome));
      return outcome;
    });
  }

  private static String digest(Assignment a, UUID evidence) {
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
            + evidence;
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
