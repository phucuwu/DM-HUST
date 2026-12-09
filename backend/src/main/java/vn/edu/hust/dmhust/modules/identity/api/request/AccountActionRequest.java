package vn.edu.hust.dmhust.modules.identity.api.request;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * The body of {@code deactivateAccount}, {@code reactivateAccount} and {@code resetPassword}: the
 * administrator's reason, required since S2-F12 slice S4 ([DEC12] F-1; AC-S2-F12-003-01).
 */
// TRACE: US-S2-F12-003 AC-S2-F12-003-01
@Schema(
    name = "AccountActionRequest",
    additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
public record AccountActionRequest(
    @Schema(maxLength = 500, requiredMode = Schema.RequiredMode.REQUIRED) String reason) {}
