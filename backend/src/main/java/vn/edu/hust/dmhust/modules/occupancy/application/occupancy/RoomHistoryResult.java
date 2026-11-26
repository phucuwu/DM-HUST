package vn.edu.hust.dmhust.modules.occupancy.application.occupancy;

import java.util.List;

public record RoomHistoryResult<T>(String source, List<T> entries) {

  public RoomHistoryResult {
    entries = entries == null ? List.of() : List.copyOf(entries);
  }
}
