package vn.edu.hust.dmhust.modules.identity.application.error;

import java.time.Duration;
import java.util.List;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ErrorKind;
import vn.edu.hust.dmhust.platform.error.ValidationError;

/**
 * The identity error codes of SD-06 (research Part A), each with its {@link ErrorKind} and a
 * generic message. Messages never reveal whether an email exists, nor SQL, stack traces, tokens or
 * passwords.
 */
// TRACE: US-S1-F02-011 AC-S1-F02-011-02
public enum IdentityErrorCode {
  AUTH_INVALID_CREDENTIALS(ErrorKind.UNAUTHENTICATED, "The email or password is incorrect."),
  ACCOUNT_NOT_ELIGIBLE(ErrorKind.FORBIDDEN, "This account cannot sign in."),
  AUTH_REQUIRED(ErrorKind.UNAUTHENTICATED, "Authentication is required."),
  PASSWORD_CHANGE_REQUIRED(ErrorKind.FORBIDDEN, "The password must be changed first."),
  PROFILE_NOT_APPROVED(ErrorKind.FORBIDDEN, "The student profile is not approved yet."),
  FORBIDDEN(ErrorKind.FORBIDDEN, "You do not have permission to perform this action."),
  CSRF_INVALID(ErrorKind.FORBIDDEN, "The CSRF token is missing or invalid."),
  VALIDATION_FAILED(ErrorKind.VALIDATION_FAILED, "The request is invalid."),
  EMAIL_ALREADY_USED(ErrorKind.CONFLICT, "This email is already used."),
  STUDENT_ID_TAKEN(ErrorKind.CONFLICT, "This Student ID is already used by another profile."),
  PROFILE_VERSION_CONFLICT(ErrorKind.CONFLICT, "The profile changed; reload it and try again."),
  PROFILE_STATE_CONFLICT(ErrorKind.CONFLICT, "The profile is not in a state that allows this."),
  LAST_ADMINISTRATOR(ErrorKind.CONFLICT, "The last active System Administrator must remain."),
  LINK_UNUSABLE(
      ErrorKind.CONFLICT, "This link has expired, was already used or is no longer valid."),
  GOOGLE_NOT_CONFIGURED(ErrorKind.CONFLICT, "Google sign-in is not available."),
  GOOGLE_ALREADY_LINKED(ErrorKind.CONFLICT, "A Google identity is already linked to this account."),
  RATE_LIMITED(ErrorKind.RATE_LIMITED, "Too many requests. Try again later.");

  private final ErrorKind kind;
  private final String message;

  IdentityErrorCode(ErrorKind kind, String message) {
    this.kind = kind;
    this.message = message;
  }

  public ErrorKind kind() {
    return kind;
  }

  public String message() {
    return message;
  }

  public DomainException toException() {
    return new DomainException(kind, name(), message);
  }

  public static DomainException validation(List<ValidationError> details) {
    return DomainException.validation(
        VALIDATION_FAILED.name(), VALIDATION_FAILED.message(), details);
  }

  public static DomainException rateLimited(Duration retryAfter) {
    return DomainException.rateLimited(RATE_LIMITED.name(), RATE_LIMITED.message(), retryAfter);
  }
}
