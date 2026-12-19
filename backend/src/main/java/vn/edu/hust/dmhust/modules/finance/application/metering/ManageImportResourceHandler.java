package vn.edu.hust.dmhust.modules.finance.application.metering;

import java.io.*;
import java.util.*;
import java.util.function.Function;
import java.util.function.Supplier;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.application.input.FinanceJsonBody;
import vn.edu.hust.dmhust.modules.finance.application.port.read.ImportReadRepository;
import vn.edu.hust.dmhust.modules.finance.domain.*;
import vn.edu.hust.dmhust.modules.finance.domain.ReadingBatchPolicy.SourceRow;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.platform.error.*;

/** Authorized whole-source staging only; acceptance is a separate command. */
public final class ManageImportResourceHandler {
  @FunctionalInterface
  public interface Body extends FinanceJsonBody.Body {}

  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F15-002 AC-S2-F15-002-02 AC-S2-F15-002-07
  public ReadingImport stageStream(Body source, Function<String, Create> parser) {
    var admitted = actors.requirePreflight(Operation.FINANCE_READING_MANAGE);
    var text = FinanceJsonBody.read(source);
    return stage(() -> parser.apply(text), admitted);
  }

  public record Create(
      UUID requestId, UUID sourceReference, UUID parentImportId, List<SourceRow> rows) {
    public Create {
      Objects.requireNonNull(requestId);
      Objects.requireNonNull(sourceReference);
      rows = rows == null ? null : List.copyOf(rows);
    }
  }

  private final TransactionTemplate transaction;
  private final FinanceActorGuard actors;
  private final ReadingImportCommands commands;
  private final ImportReadRepository imports;

  public ManageImportResourceHandler(
      PlatformTransactionManager manager,
      FinanceActorGuard actors,
      ReadingImportCommands commands,
      ImportReadRepository imports) {
    transaction = new TransactionTemplate(manager);
    this.actors = Objects.requireNonNull(actors);
    this.commands = Objects.requireNonNull(commands);
    this.imports = Objects.requireNonNull(imports);
  }

  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F15-002 AC-S2-F15-002-02 AC-S2-F15-002-07
  public ReadingImport stage(Supplier<Create> input) {
    return stage(input, null);
  }

  private ReadingImport stage(Supplier<Create> input, UUID admitted) {
    try {
      return transaction.execute(s -> {
        var actor = actors.requireMutation(Operation.FINANCE_READING_MANAGE);
        if (admitted != null && !admitted.equals(actor))
          throw new AccessDeniedException("Import actor changed during IO");
        var value = Objects.requireNonNull(input.get());
        if (value.parentImportId() != null && imports.find(value.parentImportId()).isEmpty())
          throw DomainException.notFound();
        return value.rows() == null
            ? commands.stage(
                actor, value.requestId(), value.sourceReference(), value.parentImportId())
            : commands.stageManual(
                actor,
                value.requestId(),
                value.sourceReference(),
                value.parentImportId(),
                value.rows());
      });
    } catch (NoSuchElementException missing) {
      throw DomainException.notFound();
    } catch (InvalidDataAccessApiUsageException translated) {
      if (translated.getCause() instanceof IllegalArgumentException cause) {
        if ("IDEMPOTENCY_CONFLICT".equals(cause.getMessage())) throw replayConflict();
        if ("Missing source, digest mismatch or unchanged resubmission".equals(cause.getMessage()))
          throw invalidSource();
      }
      throw translated;
    } catch (IllegalArgumentException invalid) {
      if ("IDEMPOTENCY_CONFLICT".equals(invalid.getMessage())) throw replayConflict();
      throw invalidSource();
    }
  }

  private static DomainException invalidSource() {
    return DomainException.validation(
        List.of(
            new ValidationError("import", "INVALID", "Invalid complete import source or values.")));
  }

  private static DomainException replayConflict() {
    return DomainException.conflict(
        "IDEMPOTENCY_CONFLICT", "Request identity was already used with different values.");
  }
}
