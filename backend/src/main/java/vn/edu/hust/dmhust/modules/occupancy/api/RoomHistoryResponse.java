package vn.edu.hust.dmhust.modules.occupancy.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import vn.edu.hust.dmhust.modules.occupancy.application.history.query.ReadRoomHistoryHandler;
import vn.edu.hust.dmhust.modules.occupancy.application.port.read.RoomHistorySource;

/**
 * HTTP response DTOs for {@code /api/occupancy/rent-history} and {@code
 * /api/occupancy/capacity-history}.
 */
public record RoomHistoryResponse<T>(String source, List<T> entries) {

  public RoomHistoryResponse {
    entries = entries == null ? List.of() : List.copyOf(entries);
  }

  public record RentEntryResponse(
      String building,
      int floor,
      String roomNumber,
      String roomType,
      Instant effectiveFrom,
      BigDecimal monthlyRentVnd) {

    public static RentEntryResponse from(RoomHistorySource.Rent rent) {
      return new RentEntryResponse(
          rent.building(),
          rent.floor(),
          rent.roomNumber(),
          rent.roomType(),
          rent.effectiveFrom(),
          rent.monthlyRentVnd());
    }
  }

  public record CapacityEntryResponse(
      String building,
      int floor,
      String roomNumber,
      String roomType,
      Instant effectiveFrom,
      int beds) {

    public static CapacityEntryResponse from(RoomHistorySource.Capacity capacity) {
      return new CapacityEntryResponse(
          capacity.building(),
          capacity.floor(),
          capacity.roomNumber(),
          capacity.roomType(),
          capacity.effectiveFrom(),
          capacity.beds());
    }
  }

  public static RoomHistoryResponse<RentEntryResponse> fromRents(
      ReadRoomHistoryHandler.History<RoomHistorySource.Rent> history) {
    return new RoomHistoryResponse<>(
        history.source(), history.entries().stream().map(RentEntryResponse::from).toList());
  }

  public static RoomHistoryResponse<CapacityEntryResponse> fromCapacities(
      ReadRoomHistoryHandler.History<RoomHistorySource.Capacity> history) {
    return new RoomHistoryResponse<>(
        history.source(), history.entries().stream().map(CapacityEntryResponse::from).toList());
  }
}
