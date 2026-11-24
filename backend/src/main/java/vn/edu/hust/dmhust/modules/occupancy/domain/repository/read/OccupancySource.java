package vn.edu.hust.dmhust.modules.occupancy.domain.repository.read;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Implementations restrict rows to this authenticated scope before fetching assignment facts. */
public interface OccupancySource {
  class Unavailable extends RuntimeException {
    public Unavailable(Throwable cause) {
      super(cause);
    }
  }

  List<RoomFacts> rooms(
      Instant reference, UUID accountId, boolean campus, String building, String roomStatus);
}
