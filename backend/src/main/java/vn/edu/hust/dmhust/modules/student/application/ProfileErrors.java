package vn.edu.hust.dmhust.modules.student.application;

import java.util.List;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import vn.edu.hust.dmhust.modules.student.domain.ProfileFieldRules;
import vn.edu.hust.dmhust.platform.web.ApiError;
import vn.edu.hust.dmhust.platform.web.ConflictException;
import vn.edu.hust.dmhust.platform.web.InvalidRequestException;

/**
 * The SD-06 answers of the student module, through the platform's exception mapping: the same codes
 * and messages as identity's {@code IdentityErrorCode}, which the student module may not use.
 */
final class ProfileErrors {

  private ProfileErrors() {}

  static ConflictException studentIdTaken() {
    return new ConflictException(
        "STUDENT_ID_TAKEN", "This Student ID is already used by another profile.");
  }

  static ConflictException versionConflict() {
    return new ConflictException(
        "PROFILE_VERSION_CONFLICT", "The profile changed; reload it and try again.");
  }

  static ConflictException stateConflict() {
    return new ConflictException(
        "PROFILE_STATE_CONFLICT", "The profile is not in a state that allows this.");
  }

  static AccessDeniedException forbidden(String why) {
    return new AccessDeniedException(why);
  }

  static AuthenticationCredentialsNotFoundException notSignedIn() {
    return new AuthenticationCredentialsNotFoundException("No signed-in account");
  }

  static InvalidRequestException invalid(List<ProfileFieldRules.Violation> violations) {
    return new InvalidRequestException(
        violations.stream()
            .map(v -> new ApiError.FieldError(v.field(), v.code(), v.message()))
            .toList());
  }

  static InvalidRequestException invalid(String field, String code, String message) {
    return new InvalidRequestException(List.of(new ApiError.FieldError(field, code, message)));
  }

  /**
   * Whether {@code failure} was caused by a violation of the named constraint. PostgreSQL names the
   * constraint, quoted, in the message of a unique violation; the driver is a runtime dependency
   * only, so its exception type is not used.
   */
  static boolean violates(Throwable failure, String constraint) {
    for (Throwable t = failure; t != null; t = t.getCause()) {
      String message = t.getMessage();
      if (message != null && message.contains("\"" + constraint + "\"")) {
        return true;
      }
    }
    return false;
  }
}
