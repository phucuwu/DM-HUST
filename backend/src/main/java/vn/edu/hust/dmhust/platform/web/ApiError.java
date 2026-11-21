package vn.edu.hust.dmhust.platform.web;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * The {@code error} object of the error envelope (contracts/platform-http.md, SD-06). Messages
 * never carry SQL, a stack trace, a token or a credential.
 */
// TRACE: US-S1-F01-003 AC-S1-F01-003-02
@JsonPropertyOrder({"code", "message", "details"})
@Schema(name = "ApiError", description = "What went wrong.")
public record ApiError(
    @Schema(description = "Stable machine-readable code, for example VALIDATION_FAILED.")
        String code,
    @Schema(description = "Human-readable text; never SQL, a stack trace or a credential.")
        String message,
    @Schema(description = "One entry per invalid input field; empty when none applies.")
        List<FieldError> details) {

  public ApiError {
    details = details == null ? List.of() : List.copyOf(details);
  }

  public static ApiError of(String code, String message) {
    return new ApiError(code, message, List.of());
  }

  /** One invalid input field. */
  @JsonPropertyOrder({"field", "code", "message"})
  @Schema(name = "FieldError", description = "One invalid input field.")
  public record FieldError(
      @Schema(description = "Name of the field or parameter.") String field,
      @Schema(description = "Machine-readable reason, for example NOT_BLANK.") String code,
      @Schema(description = "Human-readable reason.") String message) {}
}
