package vn.edu.hust.dmhust.modules.finance.application.meter;

import java.util.*;
import java.util.function.Supplier;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.application.port.read.MeterReadRepository;
import vn.edu.hust.dmhust.modules.finance.domain.Meter;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;

/** Authorized directory query; Finance staff can read meters across buildings. */
public final class ReadMeterDirectoryHandler {
  private final FinanceActorGuard actors;
  private final MeterReadRepository meters;

  public ReadMeterDirectoryHandler(FinanceActorGuard actors, MeterReadRepository meters) {
    this.actors = Objects.requireNonNull(actors);
    this.meters = Objects.requireNonNull(meters);
  }

  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 AC-S2-F15-002-01 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  public MeterReadRepository.Page read(int page, int size, Meter.Utility utility, String sort) {
    actors.requireRead(Operation.FINANCE_METER_READ);
    return readAuthorized(page, size, utility, sort);
  }

  private MeterReadRepository.Page readAuthorized(
      int page, int size, Meter.Utility utility, String sort) {
    var order = sort == null ? "id,asc" : sort;
    if (!Set.of("id,asc", "id,desc").contains(order))
      throw new IllegalArgumentException("Unsupported meter sort");
    if (page < 0 || size < 1 || size > 100)
      throw new IllegalArgumentException("Invalid meter page");
    return meters.list(page, size, Optional.ofNullable(utility), order.equals("id,desc"));
  }

  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 AC-S2-F15-002-01 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  public Optional<Meter> find(UUID meterId) {
    actors.requireRead(Operation.FINANCE_METER_READ);
    return meters.find(Objects.requireNonNull(meterId));
  }

  public record Query(int page, int size, Meter.Utility utility, String sort) {}

  // TRACE: US-S2-F15-001 US-S2-F15-002 AC-S2-F15-001-01 AC-S2-F15-001-03 AC-S2-F15-002-01
  // BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  public MeterReadRepository.Page read(Supplier<Query> query) {
    actors.requireRead(Operation.FINANCE_METER_READ);
    var input = Objects.requireNonNull(query.get());
    return readAuthorized(input.page(), input.size(), input.utility(), input.sort());
  }

  // TRACE: US-S2-F15-001 US-S2-F15-002 AC-S2-F15-001-01 AC-S2-F15-001-03 AC-S2-F15-002-01
  // BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  public Optional<MeterReadRepository.Snapshot> snapshot(Supplier<UUID> id) {
    // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 AC-S2-F15-002-01 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
    actors.requireRead(Operation.FINANCE_METER_READ);
    return meters.findSnapshot(Objects.requireNonNull(id.get()));
  }
}
