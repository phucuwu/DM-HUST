package vn.edu.hust.dmhust.modules.occupancy.api.response;

import java.math.BigDecimal;
import java.time.Instant;
import vn.edu.hust.dmhust.modules.occupancy.application.occupancy.RentHistoryResult;

public record RentEntryResponse(
    String building,
    int floor,
    String roomNumber,
    String roomType,
    Instant effectiveFrom,
    BigDecimal monthlyRentVnd) {

  public static RentEntryResponse from(RentHistoryResult rent) {
    return new RentEntryResponse(
        rent.building(),
        rent.floor(),
        rent.roomNumber(),
        rent.roomType(),
        rent.effectiveFrom(),
        rent.monthlyRentVnd());
  }
}
