package vn.edu.hust.dmhust.modules.finance.application.metering;

import java.util.*;
import java.util.function.Supplier;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.application.port.read.*;
import vn.edu.hust.dmhust.modules.finance.domain.ReadingImport;
import vn.edu.hust.dmhust.modules.finance.domain.ReadingImport.RowReport;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;

/** Internal reading and import diagnostic reader after caller permission checks. */
public final class ReadMeteringHandler {
  public record ImportRowPage(UUID importId, List<RowReport> rows, long total, int page, int size) {
    public ImportRowPage {
      Objects.requireNonNull(importId);
      rows = List.copyOf(rows);
    }
  }

  private final FinanceActorGuard actors;
  private final ImportReadRepository imports;
  private final ReadingReadRepository readings;

  public ReadMeteringHandler(
      FinanceActorGuard actors, ImportReadRepository imports, ReadingReadRepository readings) {
    this.actors = Objects.requireNonNull(actors);
    this.imports = Objects.requireNonNull(imports);
    this.readings = Objects.requireNonNull(readings);
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-02 AC-S2-F15-002-07
  public Optional<ReadingImport> findImport(UUID importId) {
    actors.requireRead(Operation.FINANCE_READING_READ);
    return imports.find(Objects.requireNonNull(importId));
  }

  // TRACE: US-S2-F15-001
  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F15-002 AC-S2-F15-002-02 AC-S2-F15-002-07
  public Optional<ReadingImport> findImportRequest(Supplier<UUID> importId) {
    actors.requireRead(Operation.FINANCE_READING_READ);
    return imports.find(Objects.requireNonNull(importId.get()));
  }

  public record ImportQuery(UUID importId, int page, int size) {}

  // TRACE: US-S2-F15-001
  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F15-002 AC-S2-F15-002-02 AC-S2-F15-002-07
  public Optional<ImportRowPage> readImportRows(Supplier<ImportQuery> query) {
    actors.requireRead(Operation.FINANCE_READING_READ);
    var value = Objects.requireNonNull(query.get());
    return importRows(value.importId(), value.page(), value.size());
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-02 AC-S2-F15-002-07
  public Optional<ImportRowPage> readImportRows(UUID importId, int page, int size) {
    actors.requireRead(Operation.FINANCE_READING_READ);
    return importRows(importId, page, size);
  }

  private Optional<ImportRowPage> importRows(UUID importId, int page, int size) {
    Objects.requireNonNull(importId);
    if (page < 0 || size < 1 || size > 100)
      throw new IllegalArgumentException("Invalid import row diagnostic page");
    return imports
        .find(importId)
        .map(found -> {
          var all = found.report();
          long offset = (long) page * size;
          if (offset >= all.size())
            return new ImportRowPage(importId, List.of(), all.size(), page, size);
          int start = (int) offset;
          int end = Math.min(all.size(), start + size);
          return new ImportRowPage(importId, all.subList(start, end), all.size(), page, size);
        });
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-08
  public Optional<ReadingReadRepository.Current> findReading(UUID readingId) {
    actors.requireRead(Operation.FINANCE_READING_READ);
    return readings.find(Objects.requireNonNull(readingId));
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-08
  public Optional<ReadingReadRepository.Page> readReadingHistory(
      UUID readingId, int page, int size) {
    actors.requireRead(Operation.FINANCE_READING_READ);
    validatePage(page, size);
    return readings.history(Objects.requireNonNull(readingId), page, size);
  }

  private static void validatePage(int page, int size) {
    if (page < 0 || size < 1 || size > 100)
      throw new IllegalArgumentException("Invalid history page");
  }
}
