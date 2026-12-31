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

  /** The charges of several rooms in one month. */
  @FunctionalInterface
  public interface Rooms {
    Result read(UUID room, Meter.Utility utility);
  }

  // TRACE: US-S2-F15-005 AC-S2-F15-002-05 AC-S2-F15-002-06 AC-S2-F15-003-02 AC-S2-F15-005-02
  public Result read(UUID room, Meter.Utility utility, YearMonth month) {
    Objects.requireNonNull(room);
    Objects.requireNonNull(utility);
    var at = observedAt(month);
    return result(room, utility, month, at, sources.read(room, utility, month, at));
  }

  // TRACE: US-S2-F15-005 AC-S2-F15-002-05 AC-S2-F15-002-06 AC-S2-F15-003-02 AC-S2-F15-005-02
  /** {@link #read} for each of these rooms, over sources read together at one instant. */
  public Rooms readRooms(Set<UUID> rooms, YearMonth month) {
    var at = observedAt(month);
    var read = sources.readRooms(rooms, month, at);
    return (room, utility) -> result(room, utility, month, at, read.read(room, utility));
  }

  private Instant observedAt(YearMonth month) {
    var at = clock.instant().truncatedTo(java.time.temporal.ChronoUnit.MICROS);
    var end =
        Objects.requireNonNull(month)
            .plusMonths(1)
            .atDay(1)
            .atStartOfDay(BusinessCalendar.defaultZone())
            .toInstant();
    if (at.isBefore(end)) throw new IllegalArgumentException("Billing month has not ended");
    return at;
  }

  private static Result result(
      UUID room,
      Meter.Utility utility,
      YearMonth month,
      Instant at,
      RoomUtilitySourceReadRepository.Snapshot basis) {
    if (!basis.roomId().equals(room)
        || basis.utility() != utility
        || !basis.month().equals(month)
        || !basis.observedAt().equals(at))
      throw new IllegalStateException("Mixed room utility source scope or reference");
    return new Result(
        new RoomUtilityCharge().calculate(room, utility, month, basis.segments()), basis);
  }
}
