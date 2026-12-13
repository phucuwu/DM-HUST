package vn.edu.hust.dmhust.modules.student.application.error;

import java.util.List;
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

  /** The per-account evidence quota would be exceeded (S2-F12 slice S9). */
  public static DomainException evidenceQuotaExceeded() {
    return DomainException.conflict(
        "EVIDENCE_QUOTA_EXCEEDED",
        "The stored supporting files would exceed the per-account limit.");
  }

  public static DomainException versionConflict() {
    return DomainException.conflict(
        "PROFILE_VERSION_CONFLICT", "The profile changed; reload it and try again.");
  }

  public static DomainException stateConflict() {
    return DomainException.conflict(
        "PROFILE_STATE_CONFLICT", "The profile is not in a state that allows this.");
  }

  public static DomainException forbidden(String why) {
    return DomainException.forbidden("FORBIDDEN", why);
  }

  public static DomainException notSignedIn() {
    return DomainException.unauthenticated("AUTH_REQUIRED", "Authentication is required.");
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
