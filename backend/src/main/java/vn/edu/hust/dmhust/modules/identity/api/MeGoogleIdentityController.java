package vn.edu.hust.dmhust.modules.identity.api;

import io.swagger.v3.oas.annotations.Operation;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.identity.api.port.AuthCookieDelivery;
import vn.edu.hust.dmhust.modules.identity.api.response.GoogleAuthorizationResponse;
import vn.edu.hust.dmhust.modules.identity.api.response.GoogleIdentityResponse;
import vn.edu.hust.dmhust.modules.identity.application.google.GoogleIdentityStatus;
import vn.edu.hust.dmhust.modules.identity.application.google.GoogleStart;
import vn.edu.hust.dmhust.modules.identity.application.google.ManageGoogleIdentityHandler;
import vn.edu.hust.dmhust.modules.identity.application.google.ReadGoogleIdentityHandler;
import vn.edu.hust.dmhust.platform.web.ApiResponse;

/** The signed-in owner's Google identity (S2-F12 slice S10; contracts/http-api.md N-8). */
@RestController
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@RequestMapping("/api/me/google-identity")
public class MeGoogleIdentityController {

  private final ManageGoogleIdentityHandler manage;
  private final ReadGoogleIdentityHandler read;
  private final AuthCookieDelivery cookies;

  public MeGoogleIdentityController(
      ManageGoogleIdentityHandler manage,
      ReadGoogleIdentityHandler read,
      AuthCookieDelivery cookies) {
    this.manage = manage;
    this.read = read;
    this.cookies = cookies;
  }

  /** Operation {@code getOwnGoogleIdentity}. */
  @Operation(operationId = "getOwnGoogleIdentity")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Whether a Google identity is linked, and whether Google is available")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "401",
      description = "AUTH_REQUIRED")
  // TRACE: US-S2-F12-006 AC-S2-F12-006-01
  @GetMapping
  public ApiResponse<GoogleIdentityResponse> get() {
    GoogleIdentityStatus status = read.own();
    return ApiResponse.ok(
        new GoogleIdentityResponse(status.linked(), status.linkedAt(), status.available()));
  }

  /** Operation {@code startGoogleLink}. */
  @Operation(operationId = "startGoogleLink")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "The Google authorization URL; a browser binding cookie is set")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "401",
      description = "AUTH_REQUIRED")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "409",
      description = "GOOGLE_ALREADY_LINKED or GOOGLE_NOT_CONFIGURED")
  // TRACE: US-S2-F12-006 AC-S2-F12-006-01 AC-S2-F12-006-02
  @PostMapping("/link-requests")
  public ResponseEntity<ApiResponse<GoogleAuthorizationResponse>> startLink() {
    GoogleStart start = manage.startLink();
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .header(HttpHeaders.SET_COOKIE, cookies.googleBinding(start.binding()))
        .body(ApiResponse.ok(new GoogleAuthorizationResponse(start.authorizationUrl())));
  }
}
