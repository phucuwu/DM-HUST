package vn.edu.hust.dmhust.modules.housing.application.staffaccess;

import java.util.List;
import java.util.UUID;

/** One row of the Accommodation Staff selector (AC-S2-F12-008-01). */
public record StaffBuildingHolder(
    UUID accountId,
    String fullName,
    String email,
    boolean active,
    List<AssignedBuilding> buildings) {

  public StaffBuildingHolder {
    buildings = List.copyOf(buildings);
  }
}
