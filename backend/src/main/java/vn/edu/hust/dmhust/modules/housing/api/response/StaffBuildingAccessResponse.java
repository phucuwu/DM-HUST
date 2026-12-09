package vn.edu.hust.dmhust.modules.housing.api.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.housing.application.staffaccess.AssignedBuilding;
import vn.edu.hust.dmhust.modules.housing.application.staffaccess.StaffBuildingAccessResult;
import vn.edu.hust.dmhust.modules.housing.application.staffaccess.StaffBuildingHolder;

/**
 * An Accommodation Staff member's building access (S2-F12 N-10, N-11). The selector fills the name,
 * email and status; a change fills the revision and whether anything changed.
 */
@Schema(name = "StaffBuildingAccess")
public record StaffBuildingAccessResponse(
    UUID accountId,
    @Schema(nullable = true) String fullName,
    @Schema(nullable = true) String email,
    @Schema(
            nullable = true,
            allowableValues = {"ACTIVE", "INACTIVE"})
        String status,
    List<Building> buildings,
    @Schema(nullable = true) Long revision,
    @Schema(nullable = true) Boolean changed) {

  public StaffBuildingAccessResponse {
    buildings = List.copyOf(buildings);
  }

  /** One assigned building. */
  @Schema(name = "StaffBuildingAccessBuilding")
  public record Building(UUID id, String code) {}

  public static StaffBuildingAccessResponse listed(StaffBuildingHolder holder) {
    return new StaffBuildingAccessResponse(
        holder.accountId(),
        holder.fullName(),
        holder.email(),
        holder.active() ? "ACTIVE" : "INACTIVE",
        buildings(holder.buildings()),
        null,
        null);
  }

  public static StaffBuildingAccessResponse changed(StaffBuildingAccessResult result) {
    return new StaffBuildingAccessResponse(
        result.accountId(),
        null,
        null,
        null,
        buildings(result.buildings()),
        result.revision(),
        result.changed());
  }

  private static List<Building> buildings(List<AssignedBuilding> buildings) {
    return buildings.stream().map(b -> new Building(b.id(), b.code())).toList();
  }
}
