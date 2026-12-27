package vn.edu.hust.dmhust.modules.finance.application.billing;

import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.Function;
import java.util.function.Supplier;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.*;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.application.input.FinanceJsonBody;
import vn.edu.hust.dmhust.modules.finance.application.port.read.*;
import vn.edu.hust.dmhust.modules.finance.domain.*;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.*;
import vn.edu.hust.dmhust.platform.error.*;

/** Standalone interactive command only; internal report/notification consumers retain pure cuts. */
public final class ManageFinancialReferenceHandler {
  public record Create(UUID requestId, Instant asOf) {}

  private final TransactionTemplate transaction;
  private final FinanceActorGuard actors;
  private final Clock clock;
  private final RequestWriteRepository requests;
  private final java.util.function.Consumer<FinancialReadReference> insertReference;
  private final FinancialReferenceReadRepository references;
  private final PostedBalanceReadRepository balances;
  private final ObjectReader reader;
  private final ObjectWriter writer;

  public ManageFinancialReferenceHandler(
      PlatformTransactionManager manager,
      FinanceActorGuard actors,
      Clock clock,
      RequestWriteRepository requests,
      FinancialReferenceWriteRepository writes,
      FinancialReferenceReadRepository references,
      PostedBalanceReadRepository balances,
      ObjectMapper json) {
    transaction = new TransactionTemplate(Objects.requireNonNull(manager));
    this.actors = Objects.requireNonNull(actors);
    this.clock = Objects.requireNonNull(clock);
    this.requests = Objects.requireNonNull(requests);
    insertReference = Objects.requireNonNull(writes)::insert;
    this.references = Objects.requireNonNull(references);
    this.balances = Objects.requireNonNull(balances);
    reader =
        Objects.requireNonNull(json)
            .readerFor(FinancialReadReference.class)
            .with(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .with(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    writer = json.writer();
  }

  // TRACE: US-S2-F15-001
  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F15-008 AC-S2-F15-008-03
  public FinancialReadReference createStream(
      FinanceJsonBody.Body body, Function<String, Create> parser) {
    requireStandalone();
    var admitted = actors.requireReferencePreflight();
    var text = FinanceJsonBody.read(body);
    return create(admitted, () -> parser.apply(text));
  }

  // TRACE: US-S2-F15-001
  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F15-008 AC-S2-F15-008-03
  public FinancialReadReference captureForRead() {
    requireStandalone();
    var admitted = actors.requireReferencePreflight();
    return create(
        admitted,
        () -> new Create(UUID.randomUUID(), clock.instant().truncatedTo(ChronoUnit.MICROS)));
  }

  // TRACE: US-S2-F15-008 AC-S2-F15-008-03
  public FinancialReadReference captureForRead(Instant asOf) {
    requireStandalone();
    var admitted = actors.requireReferencePreflight();
    return create(admitted, () -> new Create(UUID.randomUUID(), Objects.requireNonNull(asOf)));
  }

  private static void requireStandalone() {
    if (org.springframework.transaction.support.TransactionSynchronizationManager
        .isActualTransactionActive())
      throw new IllegalStateException(
          "Interactive reference acquisition requires its own command transaction");
  }

  private FinancialReadReference create(UUID admitted, Supplier<Create> inputSupplier) {
    try {
      return transaction.execute(status -> {
        var actor = actors.requireReferenceCapture();
        if (!admitted.equals(actor))
          throw new AccessDeniedException("Reference actor changed during IO");
        var input = Objects.requireNonNull(inputSupplier.get());
        var at = clock.instant().truncatedTo(ChronoUnit.MICROS);
        if (input.requestId() == null
            || input.asOf() == null
            || input.asOf().getNano() % 1000 != 0
            || input.asOf().isAfter(at))
          throw DomainException.validation(
              List.of(new ValidationError("asOf", "INVALID", "Invalid financial reference time.")));
        var scope = ReadFinancialReferenceHandler.context(actor);
        var request =
            new FinanceRequest(
                actor,
                "FINANCIAL_REFERENCE_V1",
                "balance-references",
                input.requestId(),
                ReadFinancialReferenceHandler.digest(
                    "F15-FINANCIAL-REFERENCE:v1\n" + scope + "\n" + input.asOf()),
                at);
        var replay = requests.claim(request);
        if (replay.isPresent()) {
          FinancialReadReference original = Objects.requireNonNull(reader.readValue(replay.get()));
          if (!original.asOf().equals(input.asOf())
              || !original.authorizedContextHash().equals(scope)
              || !references.find(original.id(), scope).filter(original::equals).isPresent())
            throw new IllegalStateException("Invalid retained reference replay");
          return original;
        }
        var cut = Objects.requireNonNull(balances.capture(input.asOf()));
        if (!cut.asOf().equals(input.asOf()))
          throw new IllegalStateException("Producer changed financial reference time");
        var saved =
            new FinancialReadReference(
                UUID.randomUUID(), cut.asOf(), cut.ledgerRevision(), scope, at, null);
        insertReference.accept(saved);
        requests.complete(request, writer.writeValueAsString(saved));
        return saved;
      });
    } catch (InvalidDataAccessApiUsageException translated) {
      if (translated.getCause() instanceof IllegalArgumentException invalid
          && "IDEMPOTENCY_CONFLICT".equals(invalid.getMessage())) throw conflict();
      throw translated;
    } catch (IllegalArgumentException invalid) {
      if ("IDEMPOTENCY_CONFLICT".equals(invalid.getMessage())) throw conflict();
      throw invalid;
    }
  }

  private static DomainException conflict() {
    return DomainException.conflict(
        "IDEMPOTENCY_CONFLICT", "Request identity was used with different values.");
  }
}
