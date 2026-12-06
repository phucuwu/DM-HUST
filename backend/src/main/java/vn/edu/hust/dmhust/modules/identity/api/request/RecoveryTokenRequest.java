package vn.edu.hust.dmhust.modules.identity.api.request;

import io.swagger.v3.oas.annotations.media.Schema;

/** The body of a replacement confirmation: the emailed token (S2-F12 N-5). */
// TRACE: US-S2-F12-004 AC-S2-F12-004-02
@Schema(
    name = "RecoveryTokenRequest",
    additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
public record RecoveryTokenRequest(
    @Schema(maxLength = 100, requiredMode = Schema.RequiredMode.REQUIRED) String token) {}
