package vn.edu.hust.dmhust.modules.student.api.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;

/** The body of {@code rejectCorrectionRequest}. */
@Schema(name = "CorrectionRejection", additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
public record CorrectionRejectionRequest(
    @JsonProperty
        @Schema(minLength = 1, maxLength = 500, requiredMode = Schema.RequiredMode.REQUIRED)
        String reason) {}
