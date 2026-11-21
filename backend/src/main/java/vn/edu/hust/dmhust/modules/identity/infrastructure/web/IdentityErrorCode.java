package vn.edu.hust.dmhust.modules.identity.infrastructure.web;

import org.springframework.http.HttpStatus;

/**
 * The identity error codes of SD-06 (research Part A), each with its status and a generic message.
 * Messages never reveal whether an email exists, nor SQL, stack traces, tokens or passwords.
 */
// TRACE: US-S1-F02-011 AC-S1-F02-011-02
public enum IdentityErrorCode {
  AUTH_INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "The email or password is incorrect."),
  ACCOUNT_NOT_ELIGIBLE(HttpStatus.FORBIDDEN, "This account cannot sign in."),
  AUTH_REQUIRED(HttpStatus.UNAUTHORIZED, "Authentication is required."),
  PASSWORD_CHANGE_REQUIRED(HttpStatus.FORBIDDEN, "The password must be changed first."),
  PROFILE_NOT_APPROVED(HttpStatus.FORBIDDEN, "The student profile is not approved yet."),
  FORBIDDEN(HttpStatus.FORBIDDEN, "You do not have permission to perform this action."),
  CSRF_INVALID(HttpStatus.FORBIDDEN, "The CSRF token is missing or invalid."),
  VALIDATION_FAILED(HttpStatus.BAD_REQUEST, "The request is invalid."),
  EMAIL_ALREADY_USED(HttpStatus.CONFLICT, "This email is already used."),
  STUDENT_ID_TAKEN(HttpStatus.CONFLICT, "This Student ID is already used by another profile."),
  PROFILE_VERSION_CONFLICT(HttpStatus.CONFLICT, "The profile changed; reload it and try again."),
  PROFILE_STATE_CONFLICT(HttpStatus.CONFLICT, "The profile is not in a state that allows this."),
  LAST_ADMINISTRATOR(HttpStatus.CONFLICT, "The last active System Administrator must remain."),
  RATE_LIMITED(HttpStatus.TOO_MANY_REQUESTS, "Too many requests. Try again later.");

  private final HttpStatus status;
  private final String message;

  IdentityErrorCode(HttpStatus status, String message) {
    this.status = status;
    this.message = message;
  }

  public HttpStatus status() {
    return status;
  }

  public String message() {
    return message;
  }
}
