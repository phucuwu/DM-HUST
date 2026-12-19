package vn.edu.hust.dmhust.modules.finance.application.tariff;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.function.Function;
import org.springframework.dao.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.application.input.FinanceJsonBody;
import vn.edu.hust.dmhust.modules.finance.domain.Meter;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.platform.error.*;

/** Authorized initial utility schedules over existing request/meter/source guards. */
public final class ManageTariffResourceHandler {
  public record Create(
      UUID requestId,
      UUID assignmentId,
      String expectedRevision,
      Meter.Utility utility,
      LocalDate effectiveMonth,
      BigDecimal unitPrice) {}

  public record Amendment(
      UUID requestId,
      UUID tariffId,
      long expectedRevision,
      UUID sourceCorrectionId,
      boolean cancel,
      BigDecimal unitPrice,
      UUID evidenceReference,
      String reason) {}

  private final TransactionTemplate transaction;
  private final FinanceActorGuard actors;
  private final ManageTariffHandler commands;

  public ManageTariffResourceHandler(
      PlatformTransactionManager manager, FinanceActorGuard actors, ManageTariffHandler commands) {
    transaction = new TransactionTemplate(Objects.requireNonNull(manager));
    this.actors = Objects.requireNonNull(actors);
    this.commands = Objects.requireNonNull(commands);
  }

  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F15-003 AC-S2-F15-003-01 AC-S2-F15-003-02
  public ManageTariffHandler.Outcome createStream(
      FinanceJsonBody.Body source, Function<String, Create> parser) {
    var admitted = actors.requirePreflight(Operation.FINANCE_TARIFF_MANAGE);
    var text = FinanceJsonBody.read(source);
    try {
      return transaction.execute(s -> {
        var actor = actors.requireMutation(Operation.FINANCE_TARIFF_MANAGE);
        if (!admitted.equals(actor))
          throw new AccessDeniedException("Tariff actor changed during IO");
        var v = Objects.requireNonNull(parser.apply(text));
        return commands.schedule(
            actor,
            v.requestId(),
            v.assignmentId(),
            v.expectedRevision(),
            v.utility(),
            v.effectiveMonth(),
            v.unitPrice());
      });
    } catch (DuplicateKeyException duplicate) {
      throw DomainException.conflict(
          "TARIFF_CONFLICT", "A tariff schedule already exists for this assignment and month.");
    } catch (InvalidDataAccessApiUsageException translated) {
      if (translated.getCause() instanceof IllegalArgumentException cause
          && "IDEMPOTENCY_CONFLICT".equals(cause.getMessage()))
        throw conflict("IDEMPOTENCY_CONFLICT");
      throw translated;
    } catch (IllegalArgumentException invalid) {
      var message = invalid.getMessage();
      if ("IDEMPOTENCY_CONFLICT".equals(message)) throw conflict("IDEMPOTENCY_CONFLICT");
      if ("Unknown assignment".equals(message)) throw DomainException.notFound();
      if ("Stale assignment or mismatched utility".equals(message))
        throw conflict("REVISION_CONFLICT");
      if ("Invalid or protected tariff schedule".equals(message)
          || "Past/effective tariff requires explicit correction".equals(message))
        throw conflict("TARIFF_CONFLICT");
      throw DomainException.validation(
          List.of(new ValidationError("tariff", "INVALID", "Invalid tariff schedule values.")));
    }
  }

  private static DomainException conflict(String code) {
    return DomainException.conflict(
        code, "Tariff request conflicts with its original request or current source basis.");
  }

  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F15-003 AC-S2-F15-003-01 AC-S2-F15-003-02
  public ManageTariffHandler.Outcome amendStream(
      FinanceJsonBody.Body source, Function<String, Amendment> parser) {
    var admitted = actors.requirePreflight(Operation.FINANCE_TARIFF_MANAGE);
    var text = FinanceJsonBody.read(source);
    try {
      return transaction.execute(s -> {
        var actor = actors.requireMutation(Operation.FINANCE_TARIFF_MANAGE);
        if (!admitted.equals(actor))
          throw new AccessDeniedException("Tariff actor changed during IO");
        var value = Objects.requireNonNull(parser.apply(text));
        return commands.amendFuture(
            actor,
            value.requestId(),
            value.tariffId(),
            value.expectedRevision(),
            value.sourceCorrectionId(),
            value.cancel(),
            value.unitPrice(),
            value.evidenceReference(),
            value.reason());
      });
    } catch (DuplicateKeyException duplicate) {
      throw conflict("TARIFF_CONFLICT");
    } catch (InvalidDataAccessApiUsageException translated) {
      if (translated.getCause() instanceof IllegalArgumentException cause
          && ("IDEMPOTENCY_CONFLICT".equals(cause.getMessage())
              || "Unknown tariff".equals(cause.getMessage())
              || "Stale tariff revision".equals(cause.getMessage())
              || "Stale tariff or unmatched retained correction origin".equals(cause.getMessage())
              || "Tariff is stale, protected or amendment action is invalid"
                  .equals(cause.getMessage())
              || "Missing, wrong-purpose or later correction evidence".equals(cause.getMessage())))
        throw amendmentFailure(cause);
      throw translated;
    } catch (IllegalArgumentException invalid) {
      throw amendmentFailure(invalid);
    }
  }

  private static DomainException amendmentFailure(IllegalArgumentException invalid) {
    var message = invalid.getMessage();
    if ("IDEMPOTENCY_CONFLICT".equals(message)) return conflict("IDEMPOTENCY_CONFLICT");
    if ("Unknown tariff".equals(message)) return DomainException.notFound();
    if ("Stale tariff revision".equals(message)
        || "Stale tariff or unmatched retained correction origin".equals(message))
      return conflict("REVISION_CONFLICT");
    if ("Tariff is stale, protected or amendment action is invalid".equals(message))
      return conflict("TARIFF_CONFLICT");
    if ("Missing, wrong-purpose or later correction evidence".equals(message))
      return conflict("EVIDENCE_CONFLICT");
    return DomainException.validation(
        List.of(
            new ValidationError("tariff", "INVALID", "Invalid future tariff amendment values.")));
  }
}
