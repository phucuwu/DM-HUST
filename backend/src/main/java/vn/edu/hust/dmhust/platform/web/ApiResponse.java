package vn.edu.hust.dmhust.platform.web;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * The success envelope: {@code {"success": true, "data": ..., "message": ...}}
 * (contracts/platform-http.md, SD-06). Controllers return it explicitly; nothing wraps bodies
 * behind their back.
 */
// TRACE: US-S1-F01-003 AC-S1-F01-003-02
@JsonInclude(JsonInclude.Include.ALWAYS)
@JsonPropertyOrder({"success", "data", "message"})
@Schema(name = "ApiResponse", description = "Success envelope of every ordinary JSON response.")
public record ApiResponse<T>(
    @Schema(description = "Always true on success.", requiredMode = Schema.RequiredMode.REQUIRED)
        boolean success,
    @Schema(description = "The payload of the operation; may be null.") T data,
    @Schema(description = "Optional human-readable message; null when there is none.")
        String message) {

  public static <T> ApiResponse<T> ok(T data) {
    return new ApiResponse<>(true, data, null);
  }

  public static <T> ApiResponse<T> ok(T data, String message) {
    return new ApiResponse<>(true, data, message);
  }
}
