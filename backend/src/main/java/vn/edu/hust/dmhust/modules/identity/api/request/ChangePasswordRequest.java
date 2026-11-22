package vn.edu.hust.dmhust.modules.identity.api.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;

/** The body of {@code changePassword} ({@code additionalProperties: false}). */
@Schema(
    name = "ChangePasswordRequest",
    additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
public final class ChangePasswordRequest extends StrictRequest {

  @JsonProperty(value = "currentPassword", access = JsonProperty.Access.WRITE_ONLY)
  @Schema(
      maxLength = 64,
      accessMode = Schema.AccessMode.WRITE_ONLY,
      requiredMode = Schema.RequiredMode.REQUIRED)
  private String currentPassword;

  @JsonProperty(value = "newPassword", access = JsonProperty.Access.WRITE_ONLY)
  @Schema(
      minLength = 8,
      maxLength = 64,
      accessMode = Schema.AccessMode.WRITE_ONLY,
      requiredMode = Schema.RequiredMode.REQUIRED)
  private String newPassword;

  // TRACE: US-S1-F02-012 AC-S1-F02-012-01
  public String currentPassword() {
    return currentPassword;
  }

  public String newPassword() {
    return newPassword;
  }
}
