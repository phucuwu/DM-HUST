package vn.edu.hust.dmhust.modules.occupancy.application.occupancy;

import vn.edu.hust.dmhust.modules.occupancy.domain.Occupancy;

public record OccupancyBuildingResult(
    String building, Long totalBeds, Long reserved, Long physical, Long freeCapacity) {

  OccupancyBuildingResult add(Occupancy.Counts room) {
    return new OccupancyBuildingResult(
        building,
        sum(totalBeds, room.totalBeds()),
        sum(reserved, room.reserved()),
        sum(physical, room.physical()),
        sum(freeCapacity, room.freeCapacity()));
  }

  private static Long sum(Long total, Integer count) {
    return total == null || count == null ? null : total + count;
  }
}
