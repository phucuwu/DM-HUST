package vn.edu.hust.dmhust.modules.identity.infrastructure.web;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;

/** The body of {@code login} ({@code additionalProperties: false}). */
// TRACE: US-S1-F02-011 AC-S1-F02-011-01
@Schema(name = "LoginRequest", additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
public final class LoginRequest extends StrictRequest {

  @JsonProperty("email")
  @Schema(maxLength = 254, requiredMode = Schema.RequiredMode.REQUIRED)
  private String email;

  @JsonProperty(value = "password", access = JsonProperty.Access.WRITE_ONLY)
  @Schema(
      maxLength = 64,
      accessMode = Schema.AccessMode.WRITE_ONLY,
      requiredMode = Schema.RequiredMode.REQUIRED)
  private String password;

  // TRACE: US-S1-F02-011 AC-S1-F02-011-01
  public String email() {
    return email;
  }

  public String password() {
    return password;
  }
}
