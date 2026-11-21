package vn.edu.hust.dmhust.modules.student.infrastructure.web;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import vn.edu.hust.dmhust.platform.web.ApiError;
import vn.edu.hust.dmhust.platform.web.InvalidRequestException;

/**
 * Refuses query parameters an own-data operation does not declare, with 400 {@code
 * VALIDATION_FAILED}, so no parameter can point it at another student (BR-AUTH-04).
 */
final class OnlyParameters {

  private OnlyParameters() {}

  static void allow(HttpServletRequest request, Set<String> allowed) {
    List<ApiError.FieldError> errors =
        Collections.list(request.getParameterNames()).stream()
            .filter(name -> !allowed.contains(name))
            .sorted()
            .map(name -> new ApiError.FieldError(name, "NOT_ALLOWED", "Is not a parameter here."))
            .toList();
    if (!errors.isEmpty()) {
      throw new InvalidRequestException(errors);
    }
  }
}
