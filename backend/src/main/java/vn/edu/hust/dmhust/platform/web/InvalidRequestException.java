package vn.edu.hust.dmhust.platform.web;

import java.util.List;

/** Invalid input found outside bean validation; answered with 400 {@code VALIDATION_FAILED}. */
// TRACE: US-S1-F01-003 AC-S1-F01-003-03 AC-S1-F01-003-04
public class InvalidRequestException extends RuntimeException {

  private final List<ApiError.FieldError> details;

  public InvalidRequestException(List<ApiError.FieldError> details) {
    super("Invalid request: " + details.stream().map(ApiError.FieldError::field).toList());
    this.details = List.copyOf(details);
  }

  public List<ApiError.FieldError> details() {
    return details;
  }
}
