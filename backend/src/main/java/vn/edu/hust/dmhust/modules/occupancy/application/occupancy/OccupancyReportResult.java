package vn.edu.hust.dmhust.modules.occupancy.application.occupancy;

import java.time.Instant;
import java.util.List;

public record OccupancyReportResult(
    Instant reference,
    String source,
    List<OccupancyRoomResult> rooms,
    List<OccupancyBuildingResult> buildings) {

  public OccupancyReportResult {
    rooms = rooms == null ? List.of() : List.copyOf(rooms);
    buildings = buildings == null ? List.of() : List.copyOf(buildings);
  }
}
