package vn.edu.hust.dmhust.modules.student.infrastructure.web;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * {@code ProfileCorrection} of contracts/student-api.yaml. A field left out is not changed; a field
 * sent as null clears an optional value. Any other field, such as {@code studentId} or {@code
 * phone}, is passed on by name so the correction refuses it after the permission check.
 */
@Schema(name = "ProfileCorrection", additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
@SuppressWarnings("OptionalUsedAsFieldOrParameterType") // absent, null and a value differ here
public final class ProfileCorrectionRequest extends StrictBody {

  @JsonProperty
  @Schema(
      description = "The profile version the administrator saw.",
      requiredMode = Schema.RequiredMode.REQUIRED)
  private Long version;

  @JsonProperty
  @Schema(type = "string", minLength = 1, maxLength = 200)
  private Optional<String> fullName;

  @JsonProperty
  @Schema(type = "string", format = "email", maxLength = 254)
  private Optional<String> email;

  @JsonProperty
  @Schema(type = "string", maxLength = 200, nullable = true)
  private Optional<String> faculty;

  @JsonProperty
  @Schema(type = "string", maxLength = 200, nullable = true)
  private Optional<String> academicProgram;

  @JsonProperty
  @Schema(
      type = "string",
      allowableValues = {"STUDYING", "ON_LEAVE", "GRADUATED", "WITHDRAWN"},
      nullable = true)
  private Optional<String> enrollmentStatus;

  @JsonProperty
  @Schema(
      type = "string",
      allowableValues = {"MALE", "FEMALE", "OTHER"},
      nullable = true)
  private Optional<String> gender;

  @JsonProperty
  @Schema(
      minLength = 1,
      maxLength = 500,
      requiredMode = Schema.RequiredMode.REQUIRED,
      description = "Why the administrator corrects the profile (AC-S1-F02-010-07).")
  private String reason;

  String reason() {
    return reason;
  }

  Long version() {
    return version;
  }

  /** The fields sent, by API name, with null for an explicit null; unknown fields included. */
  Map<String, Object> changes() {
    Map<String, Object> changes = new LinkedHashMap<>();
    put(changes, "fullName", fullName);
    put(changes, "email", email);
    put(changes, "faculty", faculty);
    put(changes, "academicProgram", academicProgram);
    put(changes, "enrollmentStatus", enrollmentStatus);
    put(changes, "gender", gender);
    unknownFieldNames().forEach(name -> changes.put(name, "(not allowed)"));
    return changes;
  }

  private static void put(Map<String, Object> changes, String name, Optional<String> value) {
    if (value != null) {
      changes.put(name, value.orElse(null));
    }
  }
}
