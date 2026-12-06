package vn.edu.hust.dmhust.modules.identity.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;
import vn.edu.hust.dmhust.modules.identity.api.port.AuthCookieDelivery;
import vn.edu.hust.dmhust.modules.identity.api.port.ClientAddresses;
import vn.edu.hust.dmhust.modules.identity.api.response.GoogleAuthorizationResponse;
import vn.edu.hust.dmhust.modules.identity.application.google.GoogleOutcome;
import vn.edu.hust.dmhust.modules.identity.application.google.GoogleStart;
import vn.edu.hust.dmhust.modules.identity.application.google.ManageGoogleIdentityHandler;
import vn.edu.hust.dmhust.platform.web.ApiResponse;

/**
 * Google sign-in and the callback Google sends the browser to (S2-F12 slice S10;
 * contracts/http-api.md N-8, N-9). The callback answers with a redirect to the frontend that
 * carries neither the code nor the state, so neither reaches browser history or a Referer.
 */
@RestController
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@RequestMapping("/api/auth/google")
public class GoogleSignInController {

  /** The browser binding cookie (HttpOnly, SameSite=Lax, path /api/auth/google). */
  public static final String BINDING_COOKIE = AuthCookieDelivery.GOOGLE_BINDING_COOKIE;

  private final ManageGoogleIdentityHandler google;
  private final AuthCookieDelivery cookies;
  private final ClientAddresses addresses;
  private final String frontendBaseUrl;

  public GoogleSignInController(
      ManageGoogleIdentityHandler google,
      AuthCookieDelivery cookies,
      ClientAddresses addresses,
      @Value("${DMS_FRONTEND_BASE_URL:}") String frontendBaseUrl) {
    this.google = google;
    this.cookies = cookies;
    this.addresses = addresses;
    String base = frontendBaseUrl == null ? "" : frontendBaseUrl.strip();
    this.frontendBaseUrl = base.endsWith("/") ? base.substring(0, base.length() - 1) : base;
  }

  /** Operation {@code startGoogleSignIn}. */
  @Operation(operationId = "startGoogleSignIn")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "The Google authorization URL; a browser binding cookie is set")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "403",
      description = "CSRF_INVALID")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "409",
      description = "GOOGLE_NOT_CONFIGURED")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "429",
      description = "RATE_LIMITED for the source address, with Retry-After")
  // TRACE: US-S2-F12-006 AC-S2-F12-006-04
  @PostMapping("/sign-in-requests")
  public ResponseEntity<ApiResponse<GoogleAuthorizationResponse>> startSignIn(
      @Parameter(hidden = true) HttpServletRequest http) {
    GoogleStart start = google.startSignIn(addresses.of(http));
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .header(HttpHeaders.SET_COOKIE, cookies.googleBinding(start.binding()))
        .body(ApiResponse.ok(new GoogleAuthorizationResponse(start.authorizationUrl())));
  }

  /** Operation {@code completeGoogle}: Google's redirect target. */
  @Operation(operationId = "completeGoogle")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "302",
      description =
          "To {DMS_FRONTEND_BASE_URL}/google/result?outcome=linked|signed-in|failed[&reason=...];"
              + " on sign-in the session cookies are set")
  // TRACE: US-S2-F12-006 AC-S2-F12-006-01 AC-S2-F12-006-03 AC-S2-F12-006-04
  @GetMapping("/callback")
  public ResponseEntity<Void> callback(
      @RequestParam(required = false) String state,
      @RequestParam(required = false) String code,
      @RequestParam(required = false) String error,
      @Parameter(hidden = true) @CookieValue(name = BINDING_COOKIE, required = false)
          String binding) {
    GoogleOutcome outcome = google.complete(state, code, error, binding);
    UriComponentsBuilder target =
        UriComponentsBuilder.fromUriString(frontendBaseUrl + "/google/result");
    ResponseEntity.BodyBuilder response =
        ResponseEntity.status(HttpStatus.FOUND)
            .cacheControl(CacheControl.noStore())
            .header(HttpHeaders.SET_COOKIE, cookies.expiredGoogleBinding())
            .header("Referrer-Policy", "no-referrer");
    switch (outcome.result()) {
      case LINKED -> target.queryParam("outcome", "linked");
      case SIGNED_IN -> {
        target.queryParam("outcome", "signed-in");
        AuthCookieDelivery.CookiePair issued =
            cookies.issue(
                outcome.session().accountId(),
                outcome.session().sessionId(),
                outcome.session().refreshToken());
        response
            .header(HttpHeaders.SET_COOKIE, issued.accessHeader())
            .header(HttpHeaders.SET_COOKIE, issued.refreshHeader());
      }
      case FAILED -> target.queryParam("outcome", "failed").queryParam("reason", outcome.reason());
    }
    return response.location(URI.create(target.encode().build().toUriString())).build();
  }
}
