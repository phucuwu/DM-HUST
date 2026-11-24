package vn.edu.hust.dmhust.modules.identity.application.error;

/**
 * The identity error codes of SD-06 (research Part A), each with its status and a generic message.
 * Messages never reveal whether an email exists, nor SQL, stack traces, tokens or passwords.
 */
// TRACE: US-S1-F02-011 AC-S1-F02-011-02
public enum IdentityErrorCode {
  AUTH_INVALID_CREDENTIALS("The email or password is incorrect."),
  ACCOUNT_NOT_ELIGIBLE("This account cannot sign in."),
  AUTH_REQUIRED("Authentication is required."),
  PASSWORD_CHANGE_REQUIRED("The password must be changed first."),
  PROFILE_NOT_APPROVED("The student profile is not approved yet."),
  FORBIDDEN("You do not have permission to perform this action."),
  CSRF_INVALID("The CSRF token is missing or invalid."),
  VALIDATION_FAILED("The request is invalid."),
  EMAIL_ALREADY_USED("This email is already used."),
  STUDENT_ID_TAKEN("This Student ID is already used by another profile."),
  PROFILE_VERSION_CONFLICT("The profile changed; reload it and try again."),
  PROFILE_STATE_CONFLICT("The profile is not in a state that allows this."),
  LAST_ADMINISTRATOR("The last active System Administrator must remain."),
  RATE_LIMITED("Too many requests. Try again later.");

  private final String message;

  IdentityErrorCode(String message) {

    this.message = message;
  }

  public String message() {
    return message;
  }
}
