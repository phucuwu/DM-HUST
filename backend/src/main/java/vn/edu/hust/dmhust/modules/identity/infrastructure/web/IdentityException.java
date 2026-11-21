package vn.edu.hust.dmhust.modules.identity.infrastructure.web;

import java.time.Duration;
import java.util.List;
import java.util.Objects;
import vn.edu.hust.dmhust.platform.web.ApiError;

/**
 * An identity failure answered with one SD-06 code. The client sees only the code's generic message
 * and, for validation failures, field details.
 */
// TRACE: US-S1-F02-011 AC-S1-F02-011-02
public class IdentityException extends RuntimeException {

  private final IdentityErrorCode code;
  private final List<ApiError.FieldError> details;
  private final Duration retryAfter;

  public IdentityException(IdentityErrorCode code) {
    this(code, List.of(), null);
  }

  private IdentityException(
      IdentityErrorCode code, List<ApiError.FieldError> details, Duration retryAfter) {
    super(code.name());
    this.code = Objects.requireNonNull(code);
    this.details = List.copyOf(details);
    this.retryAfter = retryAfter;
  }

  public static IdentityException validation(List<ApiError.FieldError> details) {
    return new IdentityException(IdentityErrorCode.VALIDATION_FAILED, details, null);
  }

  public static IdentityException rateLimited(Duration retryAfter) {
    return new IdentityException(IdentityErrorCode.RATE_LIMITED, List.of(), retryAfter);
  }

  public IdentityErrorCode code() {
    return code;
  }

  public List<ApiError.FieldError> details() {
    return details;
  }

  public Duration retryAfter() {
    return retryAfter;
  }
}
