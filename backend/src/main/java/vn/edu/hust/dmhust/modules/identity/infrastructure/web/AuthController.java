package vn.edu.hust.dmhust.modules.identity.infrastructure.web;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.identity.application.RegisterStudent;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.RegistrationRateLimiter;
import vn.edu.hust.dmhust.platform.web.ApiResponse;

/** The {@code auth} operations of contracts/identity-api.yaml. */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

  private final RegisterStudent registerStudent;
  private final RegistrationRateLimiter registrationLimit;

  public AuthController(
      RegisterStudent registerStudent, RegistrationRateLimiter registrationLimit) {
    this.registerStudent = registerStudent;
    this.registrationLimit = registrationLimit;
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
}
