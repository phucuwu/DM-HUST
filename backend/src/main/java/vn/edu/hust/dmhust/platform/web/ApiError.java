package vn.edu.hust.dmhust.platform.web;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import java.util.List;

/**
 * The {@code error} object of the error envelope (contracts/platform-http.md, SD-06). Messages
 * never carry SQL, a stack trace, a token or a credential.
 */
// TRACE: US-S1-F01-003 AC-S1-F01-003-02
@JsonPropertyOrder({"code", "message", "details"})
public record ApiError(String code, String message, List<FieldError> details) {

  public ApiError {
    details = details == null ? List.of() : List.copyOf(details);
  }

  public static ApiError of(String code, String message) {
    return new ApiError(code, message, List.of());
  }

  /** One invalid input field. */
  @JsonPropertyOrder({"field", "code", "message"})
  public record FieldError(String field, String code, String message) {}
}
