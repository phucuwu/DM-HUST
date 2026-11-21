package vn.edu.hust.dmhust.modules.identity.infrastructure.web;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import vn.edu.hust.dmhust.platform.web.ApiError;

/**
 * The body of {@code register} ({@code additionalProperties: false}). Any other field, such as
 * {@code classification}, {@code roles}, {@code status} or {@code profileStatus}, is refused rather
 * than ignored, so a caller can never believe it set one (BR-AUTH-58, 60).
 */
// TRACE: US-S1-F02-010 AC-S1-F02-010-04
@Schema(name = "RegisterRequest", additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
public final class RegisterRequest {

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

  private final Set<String> unknownFields = new LinkedHashSet<>();

  public String email() {
    return email;
  }

  public String password() {
    return password;
  }

  @JsonAnySetter
  void unknownField(String name, Object ignored) {
    unknownFields.add(name);
  }

  /**
   * @throws IdentityException {@code VALIDATION_FAILED} naming each field that is not part of the
   *     operation
   */
  void rejectUnknownFields() {
    if (unknownFields.isEmpty()) {
      return;
    }
    List<ApiError.FieldError> details = new ArrayList<>();
    for (String field : unknownFields) {
      details.add(new ApiError.FieldError(field, "NOT_ALLOWED", "Cannot be set."));
    }
    throw IdentityException.validation(details);
  }
}
