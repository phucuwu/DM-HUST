package vn.edu.hust.dmhust.modules.occupancy.api.response;

import java.time.Instant;
import vn.edu.hust.dmhust.modules.occupancy.application.occupancy.CapacityHistoryResult;

public record CapacityEntryResponse(
    String building,
    int floor,
    String roomNumber,
    String roomType,
    Instant effectiveFrom,
    int beds) {

  public static CapacityEntryResponse from(CapacityHistoryResult capacity) {
    return new CapacityEntryResponse(
        capacity.building(),
        capacity.floor(),
        capacity.roomNumber(),
        capacity.roomType(),
        capacity.effectiveFrom(),
        capacity.beds());
  }
}
