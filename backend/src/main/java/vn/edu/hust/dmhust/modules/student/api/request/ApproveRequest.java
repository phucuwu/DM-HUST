package vn.edu.hust.dmhust.modules.student.api.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;

/** The body of {@code approveProfile}: the version the reviewer saw, nothing else. */
@Schema(name = "ApproveRequest", additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
public record ApproveRequest(
    @JsonProperty
        @Schema(
            description = "The profile version the reviewer saw.",
            requiredMode = Schema.RequiredMode.REQUIRED)
        Long version) {}
