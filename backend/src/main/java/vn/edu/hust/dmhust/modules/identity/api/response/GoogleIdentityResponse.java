package vn.edu.hust.dmhust.modules.identity.api.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/**
 * Whether the signed-in account has a linked Google identity (AC-S2-F12-006-01). The subject and
 * the Google email are never shown; a link cannot be removed (BR-AUTH-179).
 */
@Schema(name = "GoogleIdentity")
public record GoogleIdentityResponse(
    boolean linked, @Schema(nullable = true) Instant linkedAt, boolean available) {}
