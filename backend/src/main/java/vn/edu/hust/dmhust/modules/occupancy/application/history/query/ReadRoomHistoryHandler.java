package vn.edu.hust.dmhust.modules.occupancy.application.history.query;

import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import org.springframework.stereotype.Service;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.modules.occupancy.application.DashboardAccess;
import vn.edu.hust.dmhust.modules.occupancy.application.port.read.OccupancySource;
import vn.edu.hust.dmhust.modules.occupancy.application.port.read.RoomHistorySource;

@Service
public class ReadRoomHistoryHandler {
  private final DashboardAccess access;
  private final Optional<RoomHistorySource> source;

  public ReadRoomHistoryHandler(DashboardAccess access, Optional<RoomHistorySource> source) {
    this.access = access;
    this.source = source;
  }

  public record History<T>(String source, List<T> entries) {}

  // TRACE: US-S1-F05-002 AC-S1-F05-002-02 BR-AUTH-04 BR-AUTH-49
  public History<RoomHistorySource.Rent> rents(String building) {
    var scope = access.current(Operation.ROOM_RENT_HISTORY_READ);
    return read(s -> s.rents(scope, building));
  }

  // TRACE: US-S1-F05-002 AC-S1-F05-002-03 BR-AUTH-04 BR-AUTH-49
  public History<RoomHistorySource.Capacity> capacities(String building) {
    var scope = access.current(Operation.ROOM_CAPACITY_HISTORY_READ);
    return read(s -> s.capacities(scope, building));
  }

  private <T> History<T> read(Function<RoomHistorySource, List<T>> query) {
    if (source.isPresent()) {
      try {
        return new History<>("SYNTHETIC_DEV_ONLY", query.apply(source.get()));
      } catch (OccupancySource.Unavailable unavailable) {
        return new History<>("UNAVAILABLE", List.of());
      }
    }
    return new History<>("UNAVAILABLE", List.of());
  }
}
