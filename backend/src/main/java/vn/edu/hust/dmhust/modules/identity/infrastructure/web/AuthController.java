package vn.edu.hust.dmhust.modules.identity.infrastructure.web;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.identity.application.DescribeAccount;
import vn.edu.hust.dmhust.modules.identity.application.RegisterStudent;
import vn.edu.hust.dmhust.modules.identity.application.SignIn;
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

  private final RegisterStudent registerStudent;
  private final RegistrationRateLimiter registrationLimit;
  private final SignIn signIn;
  private final DescribeAccount describe;
  private final DmsJwtCodec codec;
  private final AuthCookies cookies;

  public AuthController(
      RegisterStudent registerStudent,
      RegistrationRateLimiter registrationLimit,
      SignIn signIn,
      DescribeAccount describe,
      DmsJwtCodec codec,
      AuthCookies cookies) {
    this.registerStudent = registerStudent;
    this.registrationLimit = registrationLimit;
    this.signIn = signIn;
    this.describe = describe;
    this.codec = codec;
    this.cookies = cookies;
  }

  /** Operation {@code register}: creates a Student account and opens no session. */
  // TRACE: US-S1-F02-010 AC-S1-F02-010-01 AC-S1-F02-010-04 AC-S1-F02-010-09 AC-S1-F02-010-11
  @PostMapping("/register")
  public ResponseEntity<ApiResponse<AccountSummaryResponse>> register(
      @RequestBody RegisterRequest request, HttpServletRequest http) {
    registrationLimit.acquire(http);
    request.rejectUnknownFields();
    RegisterStudent.Registered registered =
        registerStudent.register(request.email(), request.password());
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(ApiResponse.ok(AccountSummaryResponse.of(registered)));
  }

  /**
   * Operation {@code login}: opens a session, sets the {@code access_token} and {@code
   * refresh_token} cookies (SD-05) and answers with the account; no token is ever in the body.
   */
  // TRACE: US-S1-F02-011 AC-S1-F02-011-01 AC-S1-F02-011-02 AC-S1-F02-011-03 AC-S1-F02-011-08
  @PostMapping("/login")
  public ResponseEntity<ApiResponse<MeResponse>> login(@RequestBody LoginRequest request) {
    request.rejectUnknownFields();
    SignIn.SignedIn signedIn = signIn.signIn(request.email(), request.password());
    String accessToken = codec.encode(signedIn.accountId(), signedIn.sessionId());
    return ResponseEntity.ok()
        .header(HttpHeaders.SET_COOKIE, cookies.access(accessToken).toString())
        .header(HttpHeaders.SET_COOKIE, cookies.refresh(signedIn.refreshToken()).toString())
        .body(ApiResponse.ok(MeResponse.of(describe.describe(signedIn.accountId()))));
  }
}
