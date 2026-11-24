package vn.edu.hust.dmhust.modules.identity.api;

import org.springframework.http.HttpStatus;
import vn.edu.hust.dmhust.modules.identity.application.error.IdentityErrorCode;

public final class IdentityHttpErrors {
  private IdentityHttpErrors() {}

  public static HttpStatus status(IdentityErrorCode code) {
    return switch (code) {
      case AUTH_INVALID_CREDENTIALS -> HttpStatus.UNAUTHORIZED;
      case ACCOUNT_NOT_ELIGIBLE -> HttpStatus.FORBIDDEN;
      case AUTH_REQUIRED -> HttpStatus.UNAUTHORIZED;
      case PASSWORD_CHANGE_REQUIRED -> HttpStatus.FORBIDDEN;
      case PROFILE_NOT_APPROVED -> HttpStatus.FORBIDDEN;
      case FORBIDDEN -> HttpStatus.FORBIDDEN;
      case CSRF_INVALID -> HttpStatus.FORBIDDEN;
      case VALIDATION_FAILED -> HttpStatus.BAD_REQUEST;
      case EMAIL_ALREADY_USED -> HttpStatus.CONFLICT;
      case STUDENT_ID_TAKEN -> HttpStatus.CONFLICT;
      case PROFILE_VERSION_CONFLICT -> HttpStatus.CONFLICT;
      case PROFILE_STATE_CONFLICT -> HttpStatus.CONFLICT;
      case LAST_ADMINISTRATOR -> HttpStatus.CONFLICT;
      case RATE_LIMITED -> HttpStatus.TOO_MANY_REQUESTS;
    };
  }
}
