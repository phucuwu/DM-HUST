package vn.edu.hust.dmhust.modules.student.infrastructure.web;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import vn.edu.hust.dmhust.platform.web.ApiError;
import vn.edu.hust.dmhust.platform.web.InvalidRequestException;

/**
 * A request body with {@code additionalProperties: false}: unknown fields are refused with 400
 * {@code VALIDATION_FAILED}, never silently dropped (Spring Boot's default).
 */
abstract class StrictBody {

  private final Set<String> unknownFields = new LinkedHashSet<>();

  /** The names of the fields the body had but the schema does not declare. */
  Set<String> unknownFieldNames() {
    return Set.copyOf(unknownFields);
  }

  @JsonAnySetter
  void unknownField(String name, Object ignored) {
    unknownFields.add(name);
  }

  void rejectUnknownFields() {
    if (!unknownFields.isEmpty()) {
      List<ApiError.FieldError> details =
          unknownFields.stream()
              .map(f -> new ApiError.FieldError(f, "NOT_ALLOWED", "Cannot be set."))
              .toList();
      throw new InvalidRequestException(details);
    }
  }
}
