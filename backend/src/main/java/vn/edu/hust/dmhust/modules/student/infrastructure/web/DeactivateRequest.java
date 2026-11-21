package vn.edu.hust.dmhust.modules.student.infrastructure.web;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;

/** The body of {@code deactivateAccount}: why the account is archived (AC-S1-F02-010-07). */
@Schema(name = "DeactivateRequest", additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
public final class DeactivateRequest extends StrictBody {

  @JsonProperty
  @Schema(minLength = 1, maxLength = 500, requiredMode = Schema.RequiredMode.REQUIRED)
  private String reason;

  String reason() {
    return reason;
  }
}
