package vn.edu.hust.dmhust.modules.student.infrastructure.web;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * The body of {@code approveProfile} ({@code version}) and {@code rejectProfile} ({@code version}
 * and {@code reason}).
 */
@Schema(name = "ReviewRequest", additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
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
      description = "Required to reject; not accepted to approve.")
  private String reason;

  Long version() {
    return version;
  }

  String reason() {
    return reason;
  }
}
