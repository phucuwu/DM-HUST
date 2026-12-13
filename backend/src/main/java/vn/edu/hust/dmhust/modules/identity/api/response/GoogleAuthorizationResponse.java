package vn.edu.hust.dmhust.modules.identity.api.response;

import io.swagger.v3.oas.annotations.media.Schema;

/** Where the browser goes next to authenticate with Google (S2-F12 slice S10). */
@Schema(name = "GoogleAuthorization")
public record GoogleAuthorizationResponse(String authorizationUrl) {}
