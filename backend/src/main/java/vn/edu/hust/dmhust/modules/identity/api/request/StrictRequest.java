package vn.edu.hust.dmhust.modules.identity.api.request;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import vn.edu.hust.dmhust.modules.identity.application.error.IdentityException;
import vn.edu.hust.dmhust.modules.identity.application.error.ValidationError;

/**
 * A request body with {@code additionalProperties: false}. Spring Boot ignores unknown JSON fields
 * by default; these bodies collect them instead, and the operation refuses the request, so a caller
 * can never believe it set a field such as {@code classification} or {@code roles}.
 */
// TRACE: US-S1-F02-010 AC-S1-F02-010-04
public abstract class StrictRequest {

  private final Set<String> unknownFields = new LinkedHashSet<>();

  @JsonAnySetter
  void unknownField(String name, Object ignored) {
    unknownFields.add(name);
  }

  /**
   * @throws IdentityException {@code VALIDATION_FAILED} naming each field that is not part of the
   *     operation
   */
  public void rejectUnknownFields() {
    if (unknownFields.isEmpty()) {
      return;
    }
    List<ValidationError> details = new ArrayList<>();
    for (String field : unknownFields) {
      details.add(new ValidationError(field, "NOT_ALLOWED", "Cannot be set."));
    }
    throw IdentityException.validation(details);
  }
}
