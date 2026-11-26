package vn.edu.hust.dmhust.modules.occupancy.api.response;

import java.util.List;
import vn.edu.hust.dmhust.modules.occupancy.application.occupancy.CapacityHistoryResult;
import vn.edu.hust.dmhust.modules.occupancy.application.occupancy.RentHistoryResult;
import vn.edu.hust.dmhust.modules.occupancy.application.occupancy.RoomHistoryResult;

/**
 * HTTP response DTOs for {@code /api/occupancy/rent-history} and {@code
 * /api/occupancy/capacity-history}.
 */
public record RoomHistoryResponse<T>(String source, List<T> entries) {

  public RoomHistoryResponse {
    entries = entries == null ? List.of() : List.copyOf(entries);
  }

  public static RoomHistoryResponse<RentEntryResponse> fromRents(
      RoomHistoryResult<RentHistoryResult> history) {
    return new RoomHistoryResponse<>(
        history.source(), history.entries().stream().map(RentEntryResponse::from).toList());
  }

  public static RoomHistoryResponse<CapacityEntryResponse> fromCapacities(
      RoomHistoryResult<CapacityHistoryResult> history) {
    return new RoomHistoryResponse<>(
        history.source(), history.entries().stream().map(CapacityEntryResponse::from).toList());
  }
}
