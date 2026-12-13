package vn.edu.hust.dmhust.modules.finance.application.metering;

import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.*;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.*;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.*;
import vn.edu.hust.dmhust.modules.finance.domain.*;
import vn.edu.hust.dmhust.modules.finance.domain.ReadingBatchPolicy.SourceRow;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.RequestWriteRepository;

/**
 * C-internal replay-aware commands after the caller's fresh authorization and early actor locks.
 */
public final class ReadingImportCommands {
  private final TransactionTemplate transaction;
  private final Clock clock;
  private final Function<FinanceRequest, Optional<String>> claim;
  private final BiConsumer<FinanceRequest, String> complete;
  private final ReadingImportProcessor processor;
  private final ObjectReader staged;
  private final ObjectReader accepted;
  private final ObjectWriter writer;

  public ReadingImportCommands(
      PlatformTransactionManager manager,
      Clock clock,
      RequestWriteRepository requests,
      ReadingImportProcessor processor,
      ObjectMapper json) {
    transaction = new TransactionTemplate(manager);
    transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_MANDATORY);
    this.clock = Objects.requireNonNull(clock);
    this.processor = Objects.requireNonNull(processor);
    claim = requests::claim;
    complete = requests::complete;
    staged =
        json.readerFor(ReadingImport.class)
            .with(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .with(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    accepted =
        json.readerFor(ReadingImportAcceptance.class)
            .with(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .with(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    writer = json.writer();
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-02 AC-S2-F15-002-07
  public ReadingImport stage(UUID actor, UUID request, UUID source, UUID parent) {
    return transaction.execute(status -> {
      requireCommand();
      var key = ReadingImportRequestIdentity.csvStage(actor, request, source, parent, now());
      return run(key, staged, () -> processor.stage(UUID.randomUUID(), source, parent, actor));
    });
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-02 AC-S2-F15-002-07
  public ReadingImport stageManual(
      UUID actor, UUID request, UUID source, UUID parent, List<SourceRow> rows) {
    var input = List.copyOf(rows);
    return transaction.execute(status -> {
      requireCommand();
      var key =
          ReadingImportRequestIdentity.manualStage(actor, request, source, parent, input, now());
      return run(
          key,
          staged,
          () -> processor.stageManual(UUID.randomUUID(), source, parent, actor, input));
    });
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-02 AC-S2-F15-002-03 AC-S2-F15-002-07
  public ReadingImportAcceptance accept(UUID actor, UUID request, UUID id, long expectedRevision) {
    return transaction.execute(status -> {
      requireCommand();
      var key = ReadingImportRequestIdentity.accept(actor, request, id, expectedRevision, now());
      return run(key, accepted, () -> processor.accept(id, expectedRevision, actor));
    });
  }

  private <T> T run(FinanceRequest request, ObjectReader reader, Supplier<T> work) {
    var saved = claim.apply(request);
    if (saved.isPresent()) return Objects.requireNonNull(reader.readValue(saved.get()));
    var result = Objects.requireNonNull(work.get());
    complete.accept(request, writer.writeValueAsString(result));
    return result;
  }

  private Instant now() {
    return clock.instant().truncatedTo(ChronoUnit.MICROS);
  }

  private void requireCommand() {
    if (!TransactionSynchronizationManager.isActualTransactionActive()
        || TransactionSynchronizationManager.isCurrentTransactionReadOnly())
      throw new IllegalStateException(
          "Import commands require an authorized caller's write transaction");
  }
}
