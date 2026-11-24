package vn.edu.hust.dmhust.modules.student.application.error;

import java.util.List;

public final class InvalidRequestException extends RuntimeException {
  private final List<ValidationError> details;

  public InvalidRequestException(List<ValidationError> details) {
    super("Invalid request: " + details.stream().map(ValidationError::field).toList());
    this.details = List.copyOf(details);
  }

  public List<ValidationError> details() {
    return details;
  }
}
