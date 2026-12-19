package vn.edu.hust.dmhust.modules.finance.application.meter;

import java.math.BigDecimal;
import java.util.*;
import java.util.function.Function;
import java.util.function.Supplier;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.application.input.FinanceJsonBody;
import vn.edu.hust.dmhust.modules.finance.domain.Meter;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.platform.error.*;

/** Authorized catalog entry point; the existing command retains its original request identity. */
public final class ManageMeterCatalogHandler {
  public record Create(
      UUID requestId,
      Meter.Utility utility,
      String unit,
      String identifier,
      BigDecimal registerLimit) {}

  private final TransactionTemplate transaction;
  private final FinanceActorGuard actors;
  private final ManageMeterHandler meters;

  public ManageMeterCatalogHandler(
      PlatformTransactionManager manager, FinanceActorGuard actors, ManageMeterHandler meters) {
    transaction = new TransactionTemplate(Objects.requireNonNull(manager));
    this.actors = Objects.requireNonNull(actors);
    this.meters = Objects.requireNonNull(meters);
  }

  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F15-002 AC-S2-F15-002-01
  public Meter create(Supplier<Create> input) {
    return create(input, null);
  }

  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F15-002 AC-S2-F15-002-01
  public Meter createStream(FinanceJsonBody.Body source, Function<String, Create> parser) {
    var admitted = actors.requirePreflight(Operation.FINANCE_METER_MANAGE);
    var text = FinanceJsonBody.read(source);
    return create(() -> parser.apply(text), admitted);
  }

  private Meter create(Supplier<Create> input, UUID admitted) {
    try {
      return transaction.execute(status -> {
        var actor = actors.requireMutation(Operation.FINANCE_METER_MANAGE);
        if (admitted != null && !admitted.equals(actor))
          throw new AccessDeniedException("Meter actor changed during IO");
        var value = Objects.requireNonNull(input.get());
        return meters.create(
            actor,
            value.requestId(),
            value.utility(),
            value.unit(),
            value.identifier(),
            value.registerLimit());
      });
    } catch (DuplicateKeyException duplicate) {
      // This command's only non-upsert insertion is the natural-unique meter identity.
      throw DomainException.conflict("METER_IDENTITY_CONFLICT", "Meter identity already exists.");
    } catch (InvalidDataAccessApiUsageException translated) {
      // The actual @Repository/JPA translator wraps this existing port's argument conflict.
      if (translated.getCause() instanceof IllegalArgumentException cause
          && "IDEMPOTENCY_CONFLICT".equals(cause.getMessage()))
        throw DomainException.conflict(
            "IDEMPOTENCY_CONFLICT", "Request identity was already used with different values.");
      throw translated;
    } catch (IllegalArgumentException invalid) {
      if ("IDEMPOTENCY_CONFLICT".equals(invalid.getMessage()))
        throw DomainException.conflict(
            "IDEMPOTENCY_CONFLICT", "Request identity was already used with different values.");
      throw DomainException.validation(
          List.of(new ValidationError("meter", "INVALID", "Invalid meter values.")));
    }
  }
}
