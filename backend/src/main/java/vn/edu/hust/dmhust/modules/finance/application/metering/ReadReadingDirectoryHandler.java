package vn.edu.hust.dmhust.modules.finance.application.metering;

import java.util.*;
import java.util.function.Supplier;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.application.port.read.ReadingDirectoryReadRepository;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;

public final class ReadReadingDirectoryHandler {
  public record HistoryQuery(UUID id, int page, int size) {}

  private final FinanceActorGuard actors;
  private final ReadingDirectoryReadRepository readings;

  public ReadReadingDirectoryHandler(
      FinanceActorGuard actors, ReadingDirectoryReadRepository readings) {
    this.actors = actors;
    this.readings = readings;
  }

  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F15-002 AC-S2-F15-002-08
  public ReadingDirectoryReadRepository.Page page(
      Supplier<ReadingDirectoryReadRepository.Query> input) {
    actors.requireRead(Operation.FINANCE_READING_READ);
    return readings.page(Objects.requireNonNull(input.get()));
  }

  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F15-002 AC-S2-F15-002-08
  public Optional<ReadingDirectoryReadRepository.Page> history(Supplier<HistoryQuery> input) {
    actors.requireRead(Operation.FINANCE_READING_READ);
    var q = Objects.requireNonNull(input.get());
    if (q.page() < 0 || q.size() < 1 || q.size() > 100)
      throw new IllegalArgumentException("Invalid reading history page");
    return readings.history(Objects.requireNonNull(q.id()), q.page(), q.size());
  }
}
