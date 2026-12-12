package vn.edu.hust.dmhust.modules.housing.application.staffaccess;

import java.util.List;
import java.util.UUID;

/**
 * The target's buildings and scope revision after a change; {@code changed} is false when the
 * request left the buildings as they were (AC-S2-F12-008-02).
 */
public record StaffBuildingAccessResult(
    UUID accountId, List<AssignedBuilding> buildings, long revision, boolean changed) {

  public StaffBuildingAccessResult {
    buildings = List.copyOf(buildings);
  }
}
