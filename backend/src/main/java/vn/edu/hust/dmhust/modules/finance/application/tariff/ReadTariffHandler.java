package vn.edu.hust.dmhust.modules.finance.application.tariff;

import java.util.*;
import java.util.function.Supplier;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.application.port.read.*;
import vn.edu.hust.dmhust.modules.finance.domain.UtilityTariff;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;

/** Internal utility tariff and paginated revision history reader. */
public class ReadTariffHandler {
  public record IdentifiedTariff(UUID id, UtilityTariff.Rate rate) {}

  public record Query(UUID tariffId, int page, int size) {}

  public record History(
      UUID tariffId,
      UtilityTariff.Rate scope,
      List<TariffHistoryReadRepository.Revision> revisions,
      long total,
      int page,
      int size) {
    public History {
      revisions = List.copyOf(revisions);
    }
  }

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

  // TRACE: US-S2-F15-001 AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F15-003 AC-S2-F15-003-02
  @Transactional(readOnly = true)
  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: AC-S2-F15-003-02
  public Optional<IdentifiedTariff> findTariffRequest(Supplier<UUID> supplied) {
    actors.requireRead(Operation.FINANCE_TARIFF_READ);
    var id = Objects.requireNonNull(supplied.get());
    return tariffs.find(id).map(rate -> new IdentifiedTariff(id, rate));
  }

  // TRACE: US-S2-F15-001 AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F15-003 AC-S2-F15-003-02
  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: AC-S2-F15-003-02
  public Optional<History> historyRequest(Supplier<Query> supplied) {
    actors.requireRead(Operation.FINANCE_TARIFF_READ);
    var query = Objects.requireNonNull(supplied.get());
    Objects.requireNonNull(query.tariffId());
    validatePage(query.page(), query.size());
    var current = tariffs.find(query.tariffId());
    if (current.isEmpty()) return Optional.empty();
    var scope = current.get();
    var page =
        history
            .read(query.tariffId(), query.page(), query.size())
            .orElseThrow(() -> new IllegalStateException("Tariff history owner disappeared"));
    if (!page.tariffId().equals(query.tariffId())
        || page.page() != query.page()
        || page.size() != query.size()
        || page.total() < 1
        || page.revisions().size() > query.size())
      throw new IllegalStateException("Inconsistent tariff history snapshot");
    for (var revision : page.revisions()) {
      if (revision.revision() < 1
          || revision.revision() > scope.revision()
          || !revision.effectiveMonth().equals(scope.effectiveMonth())
          || "CANCEL_FUTURE".equals(revision.action()) != (revision.unitPrice() == null))
        throw new IllegalStateException("Invalid retained tariff revision");
    }
    return Optional.of(
        new History(
            query.tariffId(), scope, page.revisions(), page.total(), page.page(), page.size()));
  }

  private static void validatePage(int page, int size) {
    if (page < 0 || size < 1 || size > 100)
      throw new IllegalArgumentException("Invalid history page");
  }
}
