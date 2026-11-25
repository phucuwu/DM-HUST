package vn.edu.hust.dmhust.modules.occupancy.api;

import java.time.Instant;
import java.util.List;
import vn.edu.hust.dmhust.modules.occupancy.application.dashboard.query.ReadDashboardHandler;

/** HTTP response DTO for {@code GET /api/occupancy}. */
public record OccupancyReportResponse(
    Instant reference, String source, List<RoomResponse> rooms, List<BuildingResponse> buildings) {

  public OccupancyReportResponse {
    rooms = rooms == null ? List.of() : List.copyOf(rooms);
    buildings = buildings == null ? List.of() : List.copyOf(buildings);
  }

  public record RoomResponse(
      String building,
      int floor,
      String roomNumber,
      String roomStatus,
      String roomType,
      String typeStatus,
      Integer totalBeds,
      Integer reserved,
      Integer physical,
      Integer freeCapacity,
      Boolean allocatableNow) {

    public static RoomResponse from(ReadDashboardHandler.Room room) {
      return new RoomResponse(
          room.building(),
          room.floor(),
          room.roomNumber(),
          room.roomStatus(),
          room.roomType(),
          room.typeStatus(),
          room.totalBeds(),
          room.reserved(),
          room.physical(),
          room.freeCapacity(),
          room.allocatableNow());
    }
  }

  public record BuildingResponse(
      String building, Long totalBeds, Long reserved, Long physical, Long freeCapacity) {

    public static BuildingResponse from(ReadDashboardHandler.Building building) {
      return new BuildingResponse(
          building.building(),
          building.totalBeds(),
          building.reserved(),
          building.physical(),
          building.freeCapacity());
    }
  }

  public static OccupancyReportResponse from(ReadDashboardHandler.Report report) {
    return new OccupancyReportResponse(
        report.reference(),
        report.source(),
        report.rooms().stream().map(RoomResponse::from).toList(),
        report.buildings().stream().map(BuildingResponse::from).toList());
  }
}
