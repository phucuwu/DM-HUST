package vn.edu.hust.dmhust.modules.occupancy.domain.repository.read;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public interface RoomHistorySource {
  record Scope(java.util.UUID accountId, boolean campus) {}

  record Rent(
      String building,
      int floor,
      String roomNumber,
      String roomType,
      Instant effectiveFrom,
      BigDecimal monthlyRentVnd) {}

  record Capacity(
      String building,
      int floor,
      String roomNumber,
      String roomType,
      Instant effectiveFrom,
      int beds) {}

  List<Rent> rents(Scope scope, String building);

  List<Capacity> capacities(Scope scope, String building);
}
