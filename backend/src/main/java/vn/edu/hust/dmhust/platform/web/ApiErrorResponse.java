package vn.edu.hust.dmhust.platform.web;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * The error envelope: {@code {"success": false, "data": null, "error": {...}}}
 * (contracts/platform-http.md).
 */
// TRACE: US-S1-F01-003 AC-S1-F01-003-02
@JsonInclude(JsonInclude.Include.ALWAYS)
@JsonPropertyOrder({"success", "data", "error"})
@Schema(name = "ApiErrorResponse", description = "Error envelope of every ordinary JSON error.")
public record ApiErrorResponse(
    @Schema(description = "Always false on error.") boolean success,
    @Schema(description = "Always null on error.", nullable = true) Object data,
    @Schema(description = "What went wrong.") ApiError error) {

  public static ApiErrorResponse of(ApiError error) {
    return new ApiErrorResponse(false, null, error);
  }

  public static ApiErrorResponse of(String code, String message) {
    return of(ApiError.of(code, message));
  }
}
