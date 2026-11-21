package vn.edu.hust.dmhust.modules.student.infrastructure.web;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import vn.edu.hust.dmhust.modules.student.domain.ProfileInput;

/** {@code StudentProfileInput} of contracts/identity-api.yaml. Enumerations arrive as text. */
@Schema(name = "StudentProfileInput", additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
public final class StudentProfileRequest extends StrictBody {

  @JsonProperty
  @Schema(minLength = 1, maxLength = 20, requiredMode = Schema.RequiredMode.REQUIRED)
  private String studentId;

  @JsonProperty
  @Schema(minLength = 1, maxLength = 200, requiredMode = Schema.RequiredMode.REQUIRED)
  private String fullName;

  @JsonProperty
  @Schema(maxLength = 20, nullable = true)
  private String phone;

  @JsonProperty
  @Schema(maxLength = 200, nullable = true)
  private String faculty;

  @JsonProperty
  @Schema(maxLength = 200, nullable = true)
  private String academicProgram;

  @JsonProperty
  @Schema(
      allowableValues = {"STUDYING", "ON_LEAVE", "GRADUATED", "WITHDRAWN"},
      nullable = true)
  private String enrollmentStatus;

  @JsonProperty
  @Schema(
      allowableValues = {"MALE", "FEMALE", "OTHER"},
      nullable = true)
  private String gender;

  ProfileInput toInput() {
    rejectUnknownFields();
    return new ProfileInput(
        studentId, fullName, phone, faculty, academicProgram, enrollmentStatus, gender);
  }
}
