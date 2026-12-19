package vn.edu.hust.dmhust.modules.finance.application.meter;

import java.util.*;
import java.util.function.Function;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.application.input.FinanceJsonBody;
import vn.edu.hust.dmhust.modules.finance.application.port.read.*;
import vn.edu.hust.dmhust.modules.finance.domain.MeterAssignmentPolicy.Assignment;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.MeterWriteRepository;
import vn.edu.hust.dmhust.modules.housing.contract.RoomDirectoryQuery;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.platform.error.*;

/** Fresh authorized entry into the atomic assignment command. */
public final class ManageMeterAssignmentResourceHandler {
  public record Draft(
      UUID requestId,
      UUID meterId,
      UUID roomId,
      java.time.Instant from,
      java.time.Instant to,
      UUID evidenceReference,
      String expectedRevision) {}

  public record Input(
      UUID requestId, Assignment assignment, UUID evidenceReference, String expectedRevision) {
    public Input(UUID requestId, Assignment assignment, UUID evidenceReference) {
      this(requestId, assignment, evidenceReference, null);
    }
  }

  @FunctionalInterface
  private interface Assign {
    ManageMeterAssignmentHandler.Outcome apply(
        UUID actor, UUID requestId, Assignment assignment, UUID evidence, String revision);
  }

  private final TransactionTemplate transaction;
  private final FinanceActorGuard actors;
  private final Assign assign;
  private RoomDirectoryQuery rooms =
      ids -> {
        throw new IllegalStateException("Room directory required for HTTP assignment");
      };
  private final Function<UUID, Optional<vn.edu.hust.dmhust.modules.finance.domain.Meter>> findMeter;

  public ManageMeterAssignmentResourceHandler(
      PlatformTransactionManager manager,
      FinanceActorGuard actors,
      ManageMeterAssignmentHandler commands) {
    transaction = new TransactionTemplate(Objects.requireNonNull(manager));
    this.actors = Objects.requireNonNull(actors);
    findMeter =
        id -> {
          throw new IllegalStateException("Verified source repositories required");
        };
    Objects.requireNonNull(commands);
    assign =
        (actor, request, assignment, evidence, revision) ->
            commands.assign(actor, request, assignment, evidence);
  }

  public ManageMeterAssignmentResourceHandler(
      PlatformTransactionManager manager,
      FinanceActorGuard actors,
      ManageMeterAssignmentHandler commands,
      MeterWriteRepository meters,
      MeterReadRepository reads,
      EvidenceReadRepository evidenceReads) {
    transaction = new TransactionTemplate(Objects.requireNonNull(manager));
    this.actors = Objects.requireNonNull(actors);
    Objects.requireNonNull(commands);
    Objects.requireNonNull(meters);
    Objects.requireNonNull(reads);
    findMeter = reads::find;
    Objects.requireNonNull(evidenceReads);
    assign =
        (actor, request, assignment, evidence, revision) ->
            commands.assignVerified(
                actor, request, assignment, evidence, revision, meters, reads, evidenceReads);
  }

  public ManageMeterAssignmentResourceHandler(
      PlatformTransactionManager manager,
      FinanceActorGuard actors,
      ManageMeterAssignmentHandler commands,
      MeterWriteRepository meters,
      MeterReadRepository reads,
      EvidenceReadRepository evidenceReads,
      RoomDirectoryQuery rooms) {
    this(manager, actors, commands, meters, reads, evidenceReads);
    this.rooms = Objects.requireNonNull(rooms);
  }

  // TRACE: US-S2-F15-001 AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04
  // TRACE: US-S2-F15-002 AC-S2-F15-002-01
  public ManageMeterAssignmentHandler.Outcome assignDraftStream(
      FinanceJsonBody.Body body, Function<String, Draft> parser) {
    return assignStream(
        body,
        text -> {
          var value = Objects.requireNonNull(parser.apply(text));
          if (!rooms.labels(Set.of(value.roomId())).containsKey(value.roomId()))
            throw DomainException.notFound();
          var meter =
              findMeter
                  .apply(value.meterId())
                  .orElseThrow(vn.edu.hust.dmhust.platform.error.DomainException::notFound);
          return new Input(
              value.requestId(),
              new Assignment(
                  value.meterId(), value.roomId(), meter.utility(), value.from(), value.to()),
              value.evidenceReference(),
              value.expectedRevision());
        });
  }

  // TRACE: US-S2-F15-001 AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04
  // TRACE: US-S2-F15-002 AC-S2-F15-002-01
  public ManageMeterAssignmentHandler.Outcome assignStream(
      FinanceJsonBody.Body body, Function<String, Input> parser) {
    UUID admitted = actors.requirePreflight(Operation.FINANCE_METER_MANAGE);
    String text = FinanceJsonBody.read(body);
    try {
      return transaction.execute(status -> {
        UUID actor = actors.requireMutation(Operation.FINANCE_METER_MANAGE);
        if (!admitted.equals(actor))
          throw new AccessDeniedException("Assignment actor changed during IO");
        var input = Objects.requireNonNull(parser.apply(text));
        return assign.apply(
            actor,
            input.requestId(),
            input.assignment(),
            input.evidenceReference(),
            input.expectedRevision());
      });
    } catch (InvalidDataAccessApiUsageException translated) {
      if (translated.getCause() instanceof IllegalArgumentException cause) throw mapInvalid(cause);
      throw translated;
    } catch (IllegalArgumentException invalid) {
      throw mapInvalid(invalid);
    }
  }

  private static DomainException mapInvalid(IllegalArgumentException invalid) {
    var message = invalid.getMessage();
    if ("IDEMPOTENCY_CONFLICT".equals(message)
        || "Overlapping room/meter assignment".equals(message)
        || "Stale meter revision or mismatched utility".equals(message))
      return DomainException.conflict(
          "IDEMPOTENCY_CONFLICT".equals(message)
              ? "IDEMPOTENCY_CONFLICT"
              : "METER_ASSIGNMENT_CONFLICT",
          "Assignment source or request changed.");
    if ("Unknown meter".equals(message) || "Unknown assignment evidence".equals(message))
      return DomainException.notFound();
    return DomainException.validation(
        List.of(
            new ValidationError(
                "assignment", "INVALID", "Invalid assignment values or evidence.")));
  }
}
