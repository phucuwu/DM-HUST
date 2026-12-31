package vn.edu.hust.dmhust.modules.finance.application.billing;

import java.time.*;
import java.util.*;
import vn.edu.hust.dmhust.modules.finance.application.port.read.RoomUtilitySourceReadRepository;
import vn.edu.hust.dmhust.modules.finance.domain.*;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

/** Internal calculation from persisted Finance facts, after caller authorization. */
public final class ReadRoomUtilityHandler {
  public record Result(
      RoomUtilityCharge.Result charge, RoomUtilitySourceReadRepository.Snapshot basis) {}

  private final Clock clock;
  private final RoomUtilitySourceReadRepository sources;

  public ReadRoomUtilityHandler(Clock clock, RoomUtilitySourceReadRepository sources) {
    this.clock = Objects.requireNonNull(clock);
    this.sources = Objects.requireNonNull(sources);
  }

  // TRACE: US-S2-F15-005 AC-S2-F15-002-05 AC-S2-F15-002-06 AC-S2-F15-003-02 AC-S2-F15-005-02
  public Result read(UUID room, Meter.Utility utility, YearMonth month) {
    var at = clock.instant().truncatedTo(java.time.temporal.ChronoUnit.MICROS);
    Objects.requireNonNull(room);
    Objects.requireNonNull(utility);
    var end =
        Objects.requireNonNull(month)
            .plusMonths(1)
            .atDay(1)
            .atStartOfDay(BusinessCalendar.defaultZone())
            .toInstant();
    if (at.isBefore(end)) throw new IllegalArgumentException("Billing month has not ended");
    var basis = sources.read(room, utility, month, at);
    if (!basis.roomId().equals(room)
        || basis.utility() != utility
        || !basis.month().equals(month)
        || !basis.observedAt().equals(at))
      throw new IllegalStateException("Mixed room utility source scope or reference");
    return new Result(
        new RoomUtilityCharge().calculate(room, utility, month, basis.segments()), basis);
  }
}
