package vn.edu.hust.dmhust.modules.student.api.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import vn.edu.hust.dmhust.modules.student.domain.ProfileInput;

/** {@code StudentProfileInput} of contracts/identity-api.yaml. Enumerations arrive as text. */
@Schema(name = "StudentProfileInput", additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
public record StudentProfileRequest(
    @JsonProperty
        @Schema(minLength = 1, maxLength = 20, requiredMode = Schema.RequiredMode.REQUIRED)
        String studentId,
    @JsonProperty
        @Schema(minLength = 1, maxLength = 200, requiredMode = Schema.RequiredMode.REQUIRED)
        String fullName,
    @JsonProperty @Schema(maxLength = 20, nullable = true) String phone,
    @JsonProperty @Schema(maxLength = 200, nullable = true) String faculty,
    @JsonProperty @Schema(maxLength = 200, nullable = true) String academicProgram,
    @JsonProperty
        @Schema(
            allowableValues = {"STUDYING", "ON_LEAVE", "GRADUATED", "WITHDRAWN"},
            nullable = true)
        String enrollmentStatus,
    @JsonProperty
        @Schema(
            allowableValues = {"MALE", "FEMALE", "OTHER"},
            nullable = true)
        String gender) {

  public ProfileInput toInput() {
    return new ProfileInput(
        studentId, fullName, phone, faculty, academicProgram, enrollmentStatus, gender);
  }
}
