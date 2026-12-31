package vn.edu.hust.dmhust.modules.finance.domain;

import java.math.BigInteger;
import java.time.*;
import java.util.*;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

/** Pure composition over complete, revision-verified room sources supplied by the caller. */
public final class MonthlyRoomUtilityPolicy {
  public record Result(
      RoomUtilityCharge.Result charge,
      Map<UUID, Integer> residentNights,
      UtilitySharePolicy.Allocation allocation) {
    public Result {
      residentNights = Map.copyOf(residentNights);
      var allocated =
          allocation.shares().values().stream().reduce(BigInteger.ZERO, BigInteger::add);
      if (!allocated.add(allocation.deferred()).equals(charge.chargeVnd()))
        throw new IllegalArgumentException("Room utility allocation does not reconcile");
    }
  }

  // TRACE: US-S2-F15-005 AC-S2-F15-005-01 AC-S2-F15-005-02 AC-S2-F15-005-04
  public Result calculate(
      UUID room,
      Meter.Utility utility,
      YearMonth month,
      List<RoomUtilityCharge.Segment> meterSegments,
      List<BillableNightPolicy.Stay> completeStays) {
    Objects.requireNonNull(room);
    var nights =
        new BillableNightPolicy(BusinessCalendar.defaultZone())
            .nights(month, List.copyOf(completeStays));
    var weights = new HashMap<UUID, Integer>();
    for (var night : nights)
      if (room.equals(night.roomId())) weights.merge(night.studentId(), 1, Math::addExact);
    var charge =
        new RoomUtilityCharge().calculate(room, utility, month, List.copyOf(meterSegments));
    var allocation = new UtilitySharePolicy().allocate(charge.chargeVnd(), weights);
    return new Result(charge, weights, allocation);
  }
}
