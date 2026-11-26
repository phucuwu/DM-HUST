package vn.edu.hust.dmhust.modules.occupancy.api.response;

import vn.edu.hust.dmhust.modules.occupancy.application.occupancy.OccupancyBuildingResult;

public record OccupancyBuildingResponse(
    String building, Long totalBeds, Long reserved, Long physical, Long freeCapacity) {

  public static OccupancyBuildingResponse from(OccupancyBuildingResult building) {
    return new OccupancyBuildingResponse(
        building.building(),
        building.totalBeds(),
        building.reserved(),
        building.physical(),
        building.freeCapacity());
  }
}
