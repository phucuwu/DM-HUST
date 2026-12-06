package vn.edu.hust.dmhust.modules.identity.api.request;

import io.swagger.v3.oas.annotations.media.Schema;

/** The body of a public recovery request: the account's email (S2-F12 N-4, N-6). */
// TRACE: US-S2-F12-004 AC-S2-F12-004-01 US-S2-F12-005 AC-S2-F12-005-01
@Schema(
    name = "RecoveryEmailRequest",
    additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
public record RecoveryEmailRequest(
    @Schema(maxLength = 254, requiredMode = Schema.RequiredMode.REQUIRED) String email) {}
