package vn.edu.hust.dmhust.modules.identity.infrastructure.web;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * The body of {@code register} ({@code additionalProperties: false}). Any other field, such as
 * {@code classification}, {@code roles}, {@code status} or {@code profileStatus}, is refused rather
 * than ignored (BR-AUTH-58, 60).
 */
// TRACE: US-S1-F02-010 AC-S1-F02-010-04
@Schema(name = "RegisterRequest", additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
public final class RegisterRequest extends StrictRequest {

  @JsonProperty("email")
  @Schema(format = "email", maxLength = 254, requiredMode = Schema.RequiredMode.REQUIRED)
  private String email;

  @JsonProperty(value = "password", access = JsonProperty.Access.WRITE_ONLY)
  @Schema(
      minLength = 8,
      maxLength = 64,
      accessMode = Schema.AccessMode.WRITE_ONLY,
      requiredMode = Schema.RequiredMode.REQUIRED)
  private String password;

  // TRACE: US-S1-F02-010 AC-S1-F02-010-04
  public String email() {
    return email;
  }

  public String password() {
    return password;
  }
}
