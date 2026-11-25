package vn.edu.hust.dmhust.modules.student.application.error;

import java.util.List;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import vn.edu.hust.dmhust.modules.student.domain.ProfileFieldRules;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ValidationError;

/**
 * The SD-06 failures of the student module, using {@link DomainException} mapped centrally by
 * {@code GlobalExceptionHandler}.
 */
public final class ProfileErrors {

  private ProfileErrors() {}

  public static DomainException studentIdTaken() {
    return DomainException.conflict(
        "STUDENT_ID_TAKEN", "This Student ID is already used by another profile.");
  }

  public static DomainException versionConflict() {
    return DomainException.conflict(
        "PROFILE_VERSION_CONFLICT", "The profile changed; reload it and try again.");
  }

  public static DomainException stateConflict() {
    return DomainException.conflict(
        "PROFILE_STATE_CONFLICT", "The profile is not in a state that allows this.");
  }

  public static AccessDeniedException forbidden(String why) {
    return new AccessDeniedException(why);
  }

  public static AuthenticationCredentialsNotFoundException notSignedIn() {
    return new AuthenticationCredentialsNotFoundException("No signed-in account");
  }

  public static DomainException invalid(List<ProfileFieldRules.Violation> violations) {
    return DomainException.validation(
        violations.stream()
            .map(v -> new ValidationError(v.field(), v.code(), v.message()))
            .toList());
  }

  public static DomainException invalid(String field, String code, String message) {
    return DomainException.validation(List.of(new ValidationError(field, code, message)));
  }
}
