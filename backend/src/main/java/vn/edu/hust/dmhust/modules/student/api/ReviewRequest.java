package vn.edu.hust.dmhust.modules.student.api;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;

/** The body of {@code rejectProfile}: {@code version} and {@code reason}. */
@Schema(name = "RejectRequest", additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
public final class ReviewRequest extends StrictBody {

  @JsonProperty
  @Schema(
      description = "The profile version the reviewer saw.",
      requiredMode = Schema.RequiredMode.REQUIRED)
  private Long version;

  @JsonProperty
  @Schema(
      minLength = 1,
      maxLength = 500,
      requiredMode = Schema.RequiredMode.REQUIRED,
      description = "Why the profile is rejected; shown to the student.")
  private String reason;

  Long version() {
    return version;
  }

  String reason() {
    return reason;
  }
}
