package vn.edu.hust.dmhust.modules.identity.api.request;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** The body of {@code changeStaffRoles} (S2-F12 N-2): the intended role set and a reason. */
// TRACE: US-S2-F12-002 AC-S2-F12-002-01
@Schema(name = "ChangeRolesRequest", additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
public record ChangeRolesRequest(
    @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<String> roles,
    @Schema(maxLength = 500, requiredMode = Schema.RequiredMode.REQUIRED) String reason) {

  /** A defensive copy; a {@code null} element becomes blank and is refused as unknown. */
  public ChangeRolesRequest {
    roles =
        roles == null ? null : List.copyOf(roles.stream().map(r -> r == null ? "" : r).toList());
  }
}
