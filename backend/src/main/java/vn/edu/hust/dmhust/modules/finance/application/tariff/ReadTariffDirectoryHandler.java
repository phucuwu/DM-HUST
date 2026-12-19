package vn.edu.hust.dmhust.modules.finance.application.tariff;

import java.util.*;
import java.util.function.Supplier;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.application.port.read.*;
import vn.edu.hust.dmhust.modules.finance.domain.UtilityTariff;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;

/** Finance-wide reads; immutable parent identities compose with same-snapshot history paging. */
public final class ReadTariffDirectoryHandler {
  public record HistoryQuery(UUID id, int page, int size) {}

  public record History(UtilityTariff.Rate identity, TariffHistoryReadRepository.Page page) {}

  private final FinanceActorGuard actors;
  private final TariffReadRepository tariffs;
  private final TariffHistoryReadRepository histories;

  public ReadTariffDirectoryHandler(
      FinanceActorGuard actors,
      TariffReadRepository tariffs,
      TariffHistoryReadRepository histories) {
    this.actors = Objects.requireNonNull(actors);
    this.tariffs = Objects.requireNonNull(tariffs);
    this.histories = Objects.requireNonNull(histories);
  }

  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F15-003 AC-S2-F15-003-02
  public TariffReadRepository.Page read(Supplier<TariffReadRepository.Query> input) {
    actors.requireRead(Operation.FINANCE_TARIFF_READ);
    return tariffs.page(Objects.requireNonNull(input.get()));
  }

  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F15-003 AC-S2-F15-003-02
  public Optional<TariffReadRepository.Entry> find(Supplier<UUID> input) {
    actors.requireRead(Operation.FINANCE_TARIFF_READ);
    var id = Objects.requireNonNull(input.get());
    return tariffs.find(id).map(r -> new TariffReadRepository.Entry(id, r));
  }

  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F15-003 AC-S2-F15-003-02
  public Optional<History> history(Supplier<HistoryQuery> input) {
    actors.requireRead(Operation.FINANCE_TARIFF_READ);
    var q = Objects.requireNonNull(input.get());
    if (q.page() < 0 || q.size() < 1 || q.size() > 100)
      throw new IllegalArgumentException("Invalid tariff history page");
    var identity = tariffs.find(Objects.requireNonNull(q.id()));
    if (identity.isEmpty()) return Optional.empty();
    return Optional.of(
        new History(
            identity.get(),
            histories
                .read(q.id(), q.page(), q.size())
                .orElseThrow(() -> new IllegalStateException("Missing retained tariff history"))));
  }
}
