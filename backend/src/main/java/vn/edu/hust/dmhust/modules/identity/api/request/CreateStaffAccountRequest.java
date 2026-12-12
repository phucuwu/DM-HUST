package vn.edu.hust.dmhust.modules.identity.api.request;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** The body of {@code createStaffAccount} (S2-F12 N-1). */
// TRACE: US-S2-F12-001 AC-S2-F12-001-01
@Schema(
    name = "CreateStaffAccountRequest",
    additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
public record CreateStaffAccountRequest(
    @Schema(maxLength = 200, requiredMode = Schema.RequiredMode.REQUIRED) String fullName,
    @Schema(maxLength = 254, requiredMode = Schema.RequiredMode.REQUIRED) String email,
    @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<String> roles) {

  /** A defensive copy; a {@code null} element becomes blank and is refused as unknown. */
  public CreateStaffAccountRequest {
    roles =
        roles == null ? null : List.copyOf(roles.stream().map(r -> r == null ? "" : r).toList());
  }
}
