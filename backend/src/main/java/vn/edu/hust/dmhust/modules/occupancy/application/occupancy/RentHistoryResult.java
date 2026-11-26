package vn.edu.hust.dmhust.modules.occupancy.application.occupancy;

import java.math.BigDecimal;
import java.time.Instant;
import vn.edu.hust.dmhust.modules.occupancy.application.port.read.RentHistoryRow;

public record RentHistoryResult(
    String building,
    int floor,
    String roomNumber,
    String roomType,
    Instant effectiveFrom,
    BigDecimal monthlyRentVnd) {

  public static RentHistoryResult from(RentHistoryRow row) {
    return new RentHistoryResult(
        row.building(),
        row.floor(),
        row.roomNumber(),
        row.roomType(),
        row.effectiveFrom(),
        row.monthlyRentVnd());
  }
}
