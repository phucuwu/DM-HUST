package vn.edu.hust.dmhust.modules.finance.application.tariff;

import java.util.*;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.application.port.read.*;
import vn.edu.hust.dmhust.modules.finance.domain.UtilityTariff;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;

/** Internal utility tariff and paginated revision history reader. */
public final class ReadTariffHandler {
  private final FinanceActorGuard actors;
  private final TariffReadRepository tariffs;
  private final TariffHistoryReadRepository history;

  public ReadTariffHandler(
      FinanceActorGuard actors, TariffReadRepository tariffs, TariffHistoryReadRepository history) {
    this.actors = Objects.requireNonNull(actors);
    this.tariffs = Objects.requireNonNull(tariffs);
    this.history = Objects.requireNonNull(history);
  }

  // TRACE: US-S2-F15-003 AC-S2-F15-003-02
  public Optional<UtilityTariff.Rate> findTariff(UUID tariffId) {
    actors.requireRead(Operation.FINANCE_TARIFF_READ);
    return tariffs.find(Objects.requireNonNull(tariffId));
  }

  // TRACE: US-S2-F15-003 AC-S2-F15-003-02
  public Optional<TariffHistoryReadRepository.Page> readTariffHistory(
      UUID tariffId, int page, int size) {
    actors.requireRead(Operation.FINANCE_TARIFF_READ);
    validatePage(page, size);
    return history.read(Objects.requireNonNull(tariffId), page, size);
  }

  private static void validatePage(int page, int size) {
    if (page < 0 || size < 1 || size > 100)
      throw new IllegalArgumentException("Invalid history page");
  }
}
