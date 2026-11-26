package vn.edu.hust.dmhust.modules.occupancy.application.occupancy;

import java.time.Instant;
import vn.edu.hust.dmhust.modules.occupancy.application.port.read.CapacityHistoryRow;

public record CapacityHistoryResult(
    String building,
    int floor,
    String roomNumber,
    String roomType,
    Instant effectiveFrom,
    int beds) {

  public static CapacityHistoryResult from(CapacityHistoryRow row) {
    return new CapacityHistoryResult(
        row.building(),
        row.floor(),
        row.roomNumber(),
        row.roomType(),
        row.effectiveFrom(),
        row.beds());
  }
}
