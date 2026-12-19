package vn.edu.hust.dmhust.modules.finance.application.meter;

import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import org.springframework.dao.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.application.input.FinanceJsonBody;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.platform.error.*;

/** Authenticated replacement entrypoint; retained proof is the source of boundary observations. */
public final class ManageMeterReplacementResourceHandler {
  public record Replace(
      UUID requestId,
      UUID assignmentId,
      String expectedRevision,
      UUID newMeterId,
      Instant boundary,
      UUID evidenceReference,
      String reason) {}

  private final TransactionTemplate transaction;
  private final FinanceActorGuard actors;

  @FunctionalInterface
  private interface ReplaceCommand {
    ManageMeterReplacementHandler.ReplacementOutcome apply(
        UUID actor,
        UUID requestId,
        UUID assignmentId,
        String expectedRevision,
        UUID newMeterId,
        Instant boundary,
        UUID evidenceReference,
        String reason);
  }

  private final ReplaceCommand command;

  public ManageMeterReplacementResourceHandler(
      PlatformTransactionManager manager,
      FinanceActorGuard actors,
      ManageMeterReplacementHandler command) {
    transaction = new TransactionTemplate(Objects.requireNonNull(manager));
    this.actors = Objects.requireNonNull(actors);
    this.command = Objects.requireNonNull(command)::replace;
  }

  // TRACE: US-S2-F15-001 AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04
  // TRACE: US-S2-F15-002 AC-S2-F15-002-01 AC-S2-F15-002-06
  public ManageMeterReplacementHandler.ReplacementOutcome replaceStream(
      FinanceJsonBody.Body body, Function<String, Replace> parser) {
    var admitted = actors.requirePreflight(Operation.FINANCE_METER_MANAGE);
    var text = FinanceJsonBody.read(body);
    try {
      return transaction.execute(status -> {
        var actor = actors.requireMutation(Operation.FINANCE_METER_MANAGE);
        if (!admitted.equals(actor))
          throw new AccessDeniedException("Meter replacement actor changed during IO");
        var value = Objects.requireNonNull(parser.apply(text));
        return command.apply(
            actor,
            value.requestId(),
            value.assignmentId(),
            value.expectedRevision(),
            value.newMeterId(),
            value.boundary(),
            value.evidenceReference(),
            value.reason());
      });
    } catch (DuplicateKeyException duplicate) {
      throw DomainException.conflict("METER_ASSIGNMENT_CONFLICT", "Replacement source changed.");
    } catch (InvalidDataAccessApiUsageException translated) {
      if (translated.getCause() instanceof IllegalArgumentException cause
          && "IDEMPOTENCY_CONFLICT".equals(cause.getMessage()))
        throw conflict("IDEMPOTENCY_CONFLICT");
      if (translated.getCause() instanceof IllegalArgumentException cause
          && "Stale assignment, unsupported boundary or replacement evidence"
              .equals(cause.getMessage())) throw conflict("METER_SOURCE_CONFLICT");
      throw translated;
    } catch (IllegalArgumentException invalid) {
      var message = invalid.getMessage();
      if ("IDEMPOTENCY_CONFLICT".equals(message)) throw conflict("IDEMPOTENCY_CONFLICT");
      if ("Unknown meter assignment".equals(message)) throw DomainException.notFound();
      if ("Stale meter assignment revision".equals(message)
          || "Stale assignment, unsupported boundary or replacement evidence".equals(message)
          || "Replacement observations conflict with actual reading history".equals(message))
        throw conflict("METER_SOURCE_CONFLICT");
      throw DomainException.validation(
          List.of(
              new ValidationError(
                  "replacement", "INVALID", "Invalid meter replacement values or evidence.")));
    } catch (NoSuchElementException missing) {
      throw DomainException.notFound();
    } catch (IllegalStateException blocked) {
      if ("Replacement affects finalized charges; linked correction required"
          .equals(blocked.getMessage())) throw conflict("PROTECTED_CHARGE_BASIS");
      throw blocked;
    }
  }

  private static DomainException conflict(String code) {
    return DomainException.conflict(code, "Replacement conflicts with current source or request.");
  }
}
