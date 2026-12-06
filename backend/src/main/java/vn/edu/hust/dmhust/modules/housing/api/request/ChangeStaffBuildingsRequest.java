package vn.edu.hust.dmhust.modules.housing.api.request;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The body of {@code changeStaffBuildings} (S2-F12 N-11): buildings to add and remove, a reason.
 */
// TRACE: US-S2-F12-008 AC-S2-F12-008-02
@Schema(
    name = "ChangeStaffBuildingsRequest",
    additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
public record ChangeStaffBuildingsRequest(
    List<UUID> add,
    List<UUID> remove,
    @Schema(maxLength = 500, requiredMode = Schema.RequiredMode.REQUIRED) String reason) {

  /** Defensive copies that keep a {@code null} element, which the handler refuses. */
  public ChangeStaffBuildingsRequest {
    add = add == null ? null : java.util.Collections.unmodifiableList(new ArrayList<>(add));
    remove =
        remove == null ? null : java.util.Collections.unmodifiableList(new ArrayList<>(remove));
  }
}
