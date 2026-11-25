package vn.edu.hust.dmhust.platform.error;

import java.time.Duration;
import java.util.List;
import java.util.Objects;

/**
 * Framework-free domain/application exception mapped centrally by {@code GlobalExceptionHandler}.
 * The message is returned to the client in the error envelope and must never contain SQL, stack
 * traces, tokens, or credentials.
 */
public final class DomainException extends RuntimeException {

  private final ErrorKind kind;
  private final String code;
  private final List<ValidationError> details;
  private final Duration retryAfter;

  // TRACE: US-S1-F02-011 AC-S1-F02-011-02
  public DomainException(ErrorKind kind, String code, String message) {
    this(kind, code, message, List.of(), null);
  }

  public DomainException(
      ErrorKind kind,
      String code,
      String message,
      List<ValidationError> details,
      Duration retryAfter) {
    super(Objects.requireNonNull(message, "message"));
    this.kind = Objects.requireNonNull(kind, "kind");
    this.code = Objects.requireNonNull(code, "code");
    this.details = details == null ? List.of() : List.copyOf(details);
    this.retryAfter = retryAfter;
  }

  public static DomainException unauthenticated(String code, String message) {
    return new DomainException(ErrorKind.UNAUTHENTICATED, code, message);
  }

  public static DomainException forbidden(String code, String message) {
    return new DomainException(ErrorKind.FORBIDDEN, code, message);
  }

  public static DomainException notFound() {
    return new DomainException(
        ErrorKind.NOT_FOUND, "NOT_FOUND", "The requested resource was not found.");
  }

  public static DomainException notFound(String code, String message) {
    return new DomainException(ErrorKind.NOT_FOUND, code, message);
  }

  public static DomainException conflict(String code, String message) {
    return new DomainException(ErrorKind.CONFLICT, code, message);
  }

  public static DomainException validation(
      String code, String message, List<ValidationError> details) {
    return new DomainException(ErrorKind.VALIDATION_FAILED, code, message, details, null);
  }

  public static DomainException validation(List<ValidationError> details) {
    return validation("VALIDATION_FAILED", "The request is invalid.", details);
  }

  public static DomainException rateLimited(String code, String message, Duration retryAfter) {
    return new DomainException(ErrorKind.RATE_LIMITED, code, message, List.of(), retryAfter);
  }

  public ErrorKind kind() {
    return kind;
  }

  public String code() {
    return code;
  }

  public List<ValidationError> details() {
    return details;
  }

  public Duration retryAfter() {
    return retryAfter;
  }
}
