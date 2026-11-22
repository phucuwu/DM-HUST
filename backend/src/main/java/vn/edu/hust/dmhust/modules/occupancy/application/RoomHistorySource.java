package vn.edu.hust.dmhust.modules.occupancy.application;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public interface RoomHistorySource {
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

  List<Rent> rents(DashboardAccess.Scope scope, String building);

  List<Capacity> capacities(DashboardAccess.Scope scope, String building);
}
