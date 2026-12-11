package vn.edu.hust.dmhust.modules.identity.api.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;

/** The body of a Forgot password completion: the emailed token and the new password (N-7). */
// TRACE: US-S2-F12-005 AC-S2-F12-005-03
@Schema(
    name = "PasswordResetCompletionRequest",
    additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
public record PasswordResetCompletionRequest(
    @Schema(maxLength = 100, requiredMode = Schema.RequiredMode.REQUIRED) String token,
    @JsonProperty(value = "newPassword", access = JsonProperty.Access.WRITE_ONLY)
        @Schema(
            minLength = 8,
            maxLength = 64,
            accessMode = Schema.AccessMode.WRITE_ONLY,
            requiredMode = Schema.RequiredMode.REQUIRED)
        String newPassword) {}
