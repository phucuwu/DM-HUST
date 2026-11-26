package vn.edu.hust.dmhust.modules.occupancy.api.response;

import java.time.Instant;
import java.util.List;
import vn.edu.hust.dmhust.modules.occupancy.application.occupancy.OccupancyReportResult;

/** HTTP response DTO for {@code GET /api/occupancy}. */
public record OccupancyReportResponse(
    Instant reference,
    String source,
    List<OccupancyRoomResponse> rooms,
    List<OccupancyBuildingResponse> buildings) {

  public OccupancyReportResponse {
    rooms = rooms == null ? List.of() : List.copyOf(rooms);
    buildings = buildings == null ? List.of() : List.copyOf(buildings);
  }

  public static OccupancyReportResponse from(OccupancyReportResult report) {
    return new OccupancyReportResponse(
        report.reference(),
        report.source(),
        report.rooms().stream().map(OccupancyRoomResponse::from).toList(),
        report.buildings().stream().map(OccupancyBuildingResponse::from).toList());
  }
}
