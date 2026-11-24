package vn.edu.hust.dmhust.modules.student.application.error;

import java.util.List;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import vn.edu.hust.dmhust.modules.student.domain.ProfileFieldRules;

/**
 * The SD-06 failures of the student module, mapped by its API exception handler: the same codes and
 * messages as identity's {@code IdentityErrorCode}, which the student module may not use.
 */
public final class ProfileErrors {

  private ProfileErrors() {}

  public static ConflictException studentIdTaken() {
    return new ConflictException(
        "STUDENT_ID_TAKEN", "This Student ID is already used by another profile.");
  }

  public static ConflictException versionConflict() {
    return new ConflictException(
        "PROFILE_VERSION_CONFLICT", "The profile changed; reload it and try again.");
  }

  public static ConflictException stateConflict() {
    return new ConflictException(
        "PROFILE_STATE_CONFLICT", "The profile is not in a state that allows this.");
  }

  public static AccessDeniedException forbidden(String why) {
    return new AccessDeniedException(why);
  }

  public static AuthenticationCredentialsNotFoundException notSignedIn() {
    return new AuthenticationCredentialsNotFoundException("No signed-in account");
  }

  public static InvalidRequestException invalid(List<ProfileFieldRules.Violation> violations) {
    return new InvalidRequestException(
        violations.stream()
            .map(v -> new ValidationError(v.field(), v.code(), v.message()))
            .toList());
  }

  public static InvalidRequestException invalid(String field, String code, String message) {
    return new InvalidRequestException(List.of(new ValidationError(field, code, message)));
  }

  /**
   * Whether {@code failure} was caused by a violation of the named constraint. PostgreSQL names the
   * constraint, quoted, in the message of a unique violation; the driver is a runtime dependency
   * only, so its exception type is not used.
   */
  public static boolean violates(Throwable failure, String constraint) {
    for (Throwable t = failure; t != null; t = t.getCause()) {
      String message = t.getMessage();
      if (message != null && message.contains("\"" + constraint + "\"")) {
        return true;
      }
    }
    return false;
  }
}
