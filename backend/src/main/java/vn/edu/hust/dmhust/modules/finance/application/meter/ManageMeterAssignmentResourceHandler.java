package vn.edu.hust.dmhust.modules.finance.application.meter;

import java.util.*;
import java.util.function.Function;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.application.input.FinanceJsonBody;
import vn.edu.hust.dmhust.modules.finance.application.port.read.*;
import vn.edu.hust.dmhust.modules.finance.domain.MeterAssignmentPolicy.Assignment;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.MeterWriteRepository;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;

/** Fresh authorized entry into the atomic assignment command. */
public final class ManageMeterAssignmentResourceHandler {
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

  public ManageMeterAssignmentResourceHandler(
      PlatformTransactionManager manager,
      FinanceActorGuard actors,
      ManageMeterAssignmentHandler commands) {
    transaction = new TransactionTemplate(Objects.requireNonNull(manager));
    this.actors = Objects.requireNonNull(actors);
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
    Objects.requireNonNull(evidenceReads);
    assign =
        (actor, request, assignment, evidence, revision) ->
            commands.assignVerified(
                actor, request, assignment, evidence, revision, meters, reads, evidenceReads);
  }

  // TRACE: US-S2-F15-001 AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04
  // TRACE: US-S2-F15-002 AC-S2-F15-002-01
  public ManageMeterAssignmentHandler.Outcome assignStream(
      FinanceJsonBody.Body body, Function<String, Input> parser) {
    UUID admitted = actors.requirePreflight(Operation.FINANCE_METER_MANAGE);
    String text = FinanceJsonBody.read(body);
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
  }
}
