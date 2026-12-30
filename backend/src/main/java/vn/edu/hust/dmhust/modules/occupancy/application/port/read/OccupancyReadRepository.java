package vn.edu.hust.dmhust.modules.occupancy.application.port.read;

import java.time.Instant;
import java.util.List;

/**
 * Read-only occupancy and room-history contract. Implementations restrict rows to the authenticated
 * scope before fetching assignment facts.
 */
public interface OccupancyReadRepository {

  class Unavailable extends RuntimeException {
    public Unavailable(Throwable cause) {
      super(cause);
    }
  }

  /** The name the reports carry, so that demonstration data is never taken for real data. */
  String source();

  List<RoomFactsRow> rooms(
      Instant reference, OccupancyScope scope, String building, String roomStatus);

  List<RentHistoryRow> rents(OccupancyScope scope, String building);

  List<CapacityHistoryRow> capacities(OccupancyScope scope, String building);
}
