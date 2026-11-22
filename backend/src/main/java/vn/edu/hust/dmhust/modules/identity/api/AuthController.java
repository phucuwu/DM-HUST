package vn.edu.hust.dmhust.modules.identity.api;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.identity.api.request.LoginRequest;
import vn.edu.hust.dmhust.modules.identity.api.request.RegisterRequest;
import vn.edu.hust.dmhust.modules.identity.api.response.AccountSummaryResponse;
import vn.edu.hust.dmhust.modules.identity.api.response.MeResponse;
import vn.edu.hust.dmhust.modules.identity.application.account.query.DescribeAccount;
import vn.edu.hust.dmhust.modules.identity.application.auth.command.LogoutHandler;
import vn.edu.hust.dmhust.modules.identity.application.auth.command.RefreshCredentialHandler;
import vn.edu.hust.dmhust.modules.identity.application.auth.command.RegisterStudentHandler;
import vn.edu.hust.dmhust.modules.identity.application.auth.command.SignInHandler;
import vn.edu.hust.dmhust.modules.identity.application.error.IdentityErrorCode;
import vn.edu.hust.dmhust.modules.identity.application.error.IdentityException;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.AuthCookies;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsJwtCodec;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.RegistrationRateLimiter;
import vn.edu.hust.dmhust.platform.web.ApiResponse;

/**
 * The {@code auth} operations of contracts/identity-api.yaml. A web application only, like the
 * {@link DmsJwtCodec} it needs.
 */
@RestController
@RequestMapping("/api/auth")
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class AuthController {

  private final RegisterStudentHandler registerStudent;
  private final RegistrationRateLimiter registrationLimit;
  private final SignInHandler signIn;
  private final DescribeAccount describe;
  private final DmsJwtCodec codec;
  private final AuthCookies cookies;
  private final LogoutHandler logout;
  private final RefreshCredentialHandler refresh;
  private final IdentityQueries identity;

  public AuthController(
      RegisterStudentHandler registerStudent,
      RegistrationRateLimiter registrationLimit,
      SignInHandler signIn,
      DescribeAccount describe,
      DmsJwtCodec codec,
      AuthCookies cookies,
      LogoutHandler logout,
      RefreshCredentialHandler refresh,
      IdentityQueries identity) {
    this.registerStudent = registerStudent;
    this.registrationLimit = registrationLimit;
    this.signIn = signIn;
    this.describe = describe;
    this.codec = codec;
    this.cookies = cookies;
    this.logout = logout;
    this.refresh = refresh;
    this.identity = identity;
  }

  /** Operation {@code register}: creates a Student account and opens no session. */
  @Operation(operationId = "register")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "201",
      description = "Account created; no session")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "400",
      description = "VALIDATION_FAILED")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "403",
      description = "CSRF_INVALID")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "409",
      description = "EMAIL_ALREADY_USED")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "429",
      description = "RATE_LIMITED, with Retry-After")
  @PostMapping("/register")
  // TRACE: US-S1-F02-010 AC-S1-F02-010-01 AC-S1-F02-010-04 AC-S1-F02-010-09 AC-S1-F02-010-11
  public ResponseEntity<ApiResponse<AccountSummaryResponse>> register(
      @RequestBody RegisterRequest request, HttpServletRequest http) {
    registrationLimit.acquire(http);
    request.rejectUnknownFields();
    RegisterStudentHandler.Registered registered =
        registerStudent.register(request.email(), request.password());
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(ApiResponse.ok(AccountSummaryResponse.of(registered)));
  }

  /**
   * Operation {@code login}: opens a session, sets the {@code access_token} and {@code
   * refresh_token} cookies (SD-05) and answers with the account; no token is ever in the body.
   */
  @Operation(operationId = "login")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Signed in; access_token and refresh_token cookies set")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "400",
      description = "VALIDATION_FAILED")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "401",
      description =
          "AUTH_INVALID_CREDENTIALS, identical for unknown email, wrong password and lock")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "403",
      description = "ACCOUNT_NOT_ELIGIBLE or CSRF_INVALID")
  @PostMapping("/login")
  // TRACE: US-S1-F02-011 AC-S1-F02-011-01 AC-S1-F02-011-02 AC-S1-F02-011-03 AC-S1-F02-011-08
  public ResponseEntity<ApiResponse<MeResponse>> login(@RequestBody LoginRequest request) {
    request.rejectUnknownFields();
    SignInHandler.SignedIn signedIn = signIn.signIn(request.email(), request.password());
    String accessToken = codec.encode(signedIn.accountId(), signedIn.sessionId());
    return ResponseEntity.ok()
        .header(HttpHeaders.SET_COOKIE, cookies.access(accessToken).toString())
        .header(HttpHeaders.SET_COOKIE, cookies.refresh(signedIn.refreshToken()).toString())
        .body(ApiResponse.ok(MeResponse.of(describe.describe(signedIn.accountId()))));
  }

  /** Operation {@code getCsrfToken}: sets the readable {@code XSRF-TOKEN} cookie (SD-05). */
  // TRACE: US-S1-F02-003 AC-S1-F02-003-07
  @Operation(operationId = "getCsrfToken")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "204",
      description = "XSRF-TOKEN cookie set")
  @GetMapping("/csrf")
  public ResponseEntity<Void> csrf(CsrfToken token) {
    token.getToken(); // loading the deferred token writes the cookie
    return ResponseEntity.noContent().build();
  }

  /** Operation {@code logout}: ends the current session only and expires both cookies. */
  // TRACE: US-S1-F02-003 AC-S1-F02-003-04 AC-S1-F02-003-09 AC-S1-F02-003-10
  @Operation(operationId = "logout")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "204",
      description = "Current session ended; both cookies expired")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "401",
      description = "AUTH_REQUIRED")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "500",
      description = "The session end could not be recorded")
  @PostMapping("/logout")
  public ResponseEntity<Void> logout() {
    var account =
        identity
            .current()
            .orElseThrow(() -> new IdentityException(IdentityErrorCode.AUTH_REQUIRED));
    logout.logout(account.sessionId());
    return ResponseEntity.noContent()
        .header(HttpHeaders.SET_COOKIE, cookies.expiredAccess().toString())
        .header(HttpHeaders.SET_COOKIE, cookies.expiredRefresh().toString())
        .build();
  }

  /**
   * Operation {@code refresh}: authenticated by the {@code refresh_token} cookie alone; rotates it
   * and issues a new access token for the same session. Not activity.
   */
  // TRACE: US-S1-F02-003 AC-S1-F02-003-05
  @Operation(operationId = "refresh")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "204",
      description = "Cookies rotated; not counted as activity")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "401",
      description = "AUTH_REQUIRED")
  @PostMapping("/refresh")
  public ResponseEntity<Void> refresh(
      @CookieValue(name = AuthCookies.REFRESH, required = false) String refreshToken) {
    RefreshCredentialHandler.Refreshed refreshed = refresh.refresh(refreshToken);
    String accessToken = codec.encode(refreshed.accountId(), refreshed.sessionId());
    return ResponseEntity.noContent()
        .header(HttpHeaders.SET_COOKIE, cookies.access(accessToken).toString())
        .header(HttpHeaders.SET_COOKIE, cookies.refresh(refreshed.refreshToken()).toString())
        .build();
  }
}
