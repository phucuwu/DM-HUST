package vn.edu.hust.dmhust.modules.identity.api;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.identity.api.port.ClientAddresses;
import vn.edu.hust.dmhust.modules.identity.api.request.PasswordResetCompletionRequest;
import vn.edu.hust.dmhust.modules.identity.api.request.RecoveryEmailRequest;
import vn.edu.hust.dmhust.modules.identity.api.request.RecoveryTokenRequest;
import vn.edu.hust.dmhust.modules.identity.application.recovery.ManageRecoveryHandler;
import vn.edu.hust.dmhust.platform.web.ApiResponse;

/**
 * Public account recovery (S2-F12 slice S5; contracts/http-api.md N-4 to N-7). The two request
 * endpoints answer 202 with one body whatever the account (P-02); only a per-address denial is 429.
 */
@RestController
@RequestMapping("/api/auth")
public class RecoveryController {

  /** The one answer of a recovery request or confirmation (P-02). */
  static final Map<String, String> ACKNOWLEDGEMENT =
      Map.of(
          "message",
          "If the account can use this, an email is on its way. Check your inbox and spam folder.");

  private final ManageRecoveryHandler recovery;
  private final ClientAddresses addresses;

  public RecoveryController(ManageRecoveryHandler recovery, ClientAddresses addresses) {
    this.recovery = recovery;
    this.addresses = addresses;
  }

  /** Operation {@code requestTemporaryPasswordReplacement} (N-4). */
  @Operation(operationId = "requestTemporaryPasswordReplacement")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "202",
      description = "The common acknowledgement, whatever the account")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "403",
      description = "CSRF_INVALID")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "429",
      description = "RATE_LIMITED for the source address, with Retry-After")
  // TRACE: US-S2-F12-004 AC-S2-F12-004-01 AC-S2-F12-004-03 AC-S2-F12-004-04 AC-S2-F12-004-06
  @PostMapping("/temporary-password/replacement-requests")
  public ResponseEntity<ApiResponse<Map<String, String>>> requestReplacement(
      @RequestBody(required = false) RecoveryEmailRequest request, HttpServletRequest http) {
    recovery.requestReplacement(request == null ? null : request.email(), addresses.of(http));
    return accepted();
  }

  /** Operation {@code confirmTemporaryPasswordReplacement} (N-5). */
  @Operation(operationId = "confirmTemporaryPasswordReplacement")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "202",
      description = "Confirmed; a new temporary password is emailed")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "409",
      description = "LINK_UNUSABLE")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "403",
      description = "CSRF_INVALID")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "429",
      description = "RATE_LIMITED for the source address, with Retry-After")
  // TRACE: US-S2-F12-004 AC-S2-F12-004-02 AC-S2-F12-004-05 AC-S2-F12-004-06
  @PostMapping("/temporary-password/confirmations")
  public ResponseEntity<ApiResponse<Map<String, String>>> confirmReplacement(
      @RequestBody(required = false) RecoveryTokenRequest request, HttpServletRequest http) {
    recovery.confirmReplacement(request == null ? null : request.token(), addresses.of(http));
    return accepted();
  }

  /** Operation {@code requestPasswordReset} (N-6). */
  @Operation(operationId = "requestPasswordReset")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "202",
      description = "The common acknowledgement, whatever the account")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "403",
      description = "CSRF_INVALID")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "429",
      description = "RATE_LIMITED for the source address, with Retry-After")
  // TRACE: US-S2-F12-005 AC-S2-F12-005-01 AC-S2-F12-005-02
  @PostMapping("/password-reset-requests")
  public ResponseEntity<ApiResponse<Map<String, String>>> requestPasswordReset(
      @RequestBody(required = false) RecoveryEmailRequest request, HttpServletRequest http) {
    recovery.requestPasswordReset(request == null ? null : request.email(), addresses.of(http));
    return accepted();
  }

  /** Operation {@code completePasswordReset} (N-7). */
  @Operation(operationId = "completePasswordReset")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "204",
      description = "Password replaced; every session ended; not signed in")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "400",
      description = "VALIDATION_FAILED")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "409",
      description = "LINK_UNUSABLE")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "403",
      description = "CSRF_INVALID")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "429",
      description = "RATE_LIMITED for the source address, with Retry-After")
  // TRACE: US-S2-F12-005 AC-S2-F12-005-03 AC-S2-F12-005-04 AC-S2-F12-005-05
  @PostMapping("/password-resets")
  public ResponseEntity<Void> completePasswordReset(
      @RequestBody(required = false) PasswordResetCompletionRequest request,
      HttpServletRequest http) {
    recovery.completePasswordReset(
        request == null ? null : request.token(),
        request == null ? null : request.newPassword(),
        addresses.of(http));
    return ResponseEntity.noContent().build();
  }

  private static ResponseEntity<ApiResponse<Map<String, String>>> accepted() {
    return ResponseEntity.status(HttpStatus.ACCEPTED).body(ApiResponse.ok(ACKNOWLEDGEMENT));
  }
}
