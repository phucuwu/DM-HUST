package vn.edu.hust.dmhust.platform.error;

/** Transport-neutral error categories mapped to HTTP statuses in {@code GlobalExceptionHandler}. */
public enum ErrorKind {
  UNAUTHENTICATED,
  FORBIDDEN,
  NOT_FOUND,
  CONFLICT,
  VALIDATION_FAILED,
  RATE_LIMITED
}
