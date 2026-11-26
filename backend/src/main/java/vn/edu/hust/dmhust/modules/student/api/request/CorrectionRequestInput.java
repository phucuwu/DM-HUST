package vn.edu.hust.dmhust.modules.student.api.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** {@code CorrectionRequestInput}. */
@Schema(
    name = "CorrectionRequestInput",
    additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
public record CorrectionRequestInput(
    @JsonProperty
        @Schema(
            description = "Proposed values, by field name",
            requiredMode = Schema.RequiredMode.REQUIRED)
        Map<String, Object> changes,
    @JsonProperty
        @Schema(minLength = 1, maxLength = 500, requiredMode = Schema.RequiredMode.REQUIRED)
        String reason) {

  public CorrectionRequestInput {
    changes = changes == null ? null : Collections.unmodifiableMap(new LinkedHashMap<>(changes));
  }

  public Map<String, Object> changes() {
    return changes == null ? null : Collections.unmodifiableMap(new LinkedHashMap<>(changes));
  }
}
