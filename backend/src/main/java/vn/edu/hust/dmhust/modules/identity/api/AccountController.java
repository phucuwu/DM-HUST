package vn.edu.hust.dmhust.modules.identity.api;

import io.swagger.v3.oas.annotations.Operation;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.identity.api.request.AccountActionRequest;
import vn.edu.hust.dmhust.modules.identity.api.response.AccountStateChangeResponse;
import vn.edu.hust.dmhust.modules.identity.application.account.ManageAccountHandler;
import vn.edu.hust.dmhust.modules.identity.application.account.TemporaryPasswordResult;
import vn.edu.hust.dmhust.modules.identity.application.error.IdentityErrorCode;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;
import vn.edu.hust.dmhust.modules.identity.contract.Permissions;
import vn.edu.hust.dmhust.platform.web.ApiResponse;

/**
 * Administrative account operations under {@code /api/accounts}: password reset (BQ-27c) and
 * account deactivation/reactivation (BR-AUTH-25, BR-AUTH-36, BR-AUTH-68).
 */
@RestController
@RequestMapping("/api/accounts")
public class AccountController {

  private final IdentityQueries identity;
  private final Permissions permissions;
  private final ManageAccountHandler accounts;

  public AccountController(
      IdentityQueries identity, Permissions permissions, ManageAccountHandler accounts) {
    this.identity = identity;
    this.permissions = permissions;
    this.accounts = accounts;
  }

  /** Operation {@code resetPassword}: the temporary password is in this response only. */
  @Operation(
      operationId = "resetPassword",
      tags = {"admin-account-controller"})
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Temporary password, shown once (no-store)")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "400",
      description = "VALIDATION_FAILED (reason missing, blank or too long)")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "403",
      description = "FORBIDDEN")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "404",
      description = "No such account")
  // TRACE: US-S1-F02-012 AC-S1-F02-012-04 AC-S1-F02-012-05
  // TRACE: US-S2-F12-003 AC-S2-F12-003-01 AC-S2-F12-003-02 AC-S2-F12-001-04
  @PostMapping("/{accountId}/password-reset")
  public ResponseEntity<ApiResponse<Map<String, String>>> resetPassword(
      @PathVariable UUID accountId, @RequestBody(required = false) AccountActionRequest request) {
    TemporaryPasswordResult issued = accounts.resetPassword(accountId, reasonOf(request));
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .body(
            ApiResponse.ok(
                Map.of(
                    "temporaryPassword",
                    issued.temporaryPassword(),
                    "expiresAt",
                    issued.expiresAt().toString())));
  }

  private static String reasonOf(AccountActionRequest request) {
    return request == null ? null : request.reason();
  }

  /** Operation {@code deactivateAccount}. */
  @Operation(
      operationId = "deactivateAccount",
      tags = {"account-archive-controller"})
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Inactive; changed=false when it already was")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "400",
      description = "VALIDATION_FAILED (reason missing, blank or too long)")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "403",
      description = "FORBIDDEN")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "404",
      description = "NOT_FOUND")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "409",
      description = "LAST_ADMINISTRATOR")
  @PostMapping("/{accountId}/deactivate")
  // TRACE: US-S1-F03-004 AC-S1-F03-004-06 BR-AUTH-68
  // TRACE: US-S1-F03-004 AC-S1-F03-004-01 AC-S1-F03-004-02 AC-S1-F03-004-04 BR-AUTH-25
  // TRACE: US-S1-F03-004 AC-S1-F03-004-07 BR-AUTH-28 BR-AUTH-70 BR-AUTH-142 BR-AUTH-144
  // TRACE: US-S2-F12-003 AC-S2-F12-003-01
  public ApiResponse<AccountStateChangeResponse> deactivate(
      @PathVariable UUID accountId, @RequestBody(required = false) AccountActionRequest request) {
    CurrentAccount admin =
        identity.current().orElseThrow(IdentityErrorCode.AUTH_REQUIRED::toException);
    permissions.require(vn.edu.hust.dmhust.modules.identity.contract.Operation.ACCOUNT_DEACTIVATE);
    boolean changed = accounts.deactivate(admin.accountId(), accountId, reasonOf(request));
    return ApiResponse.ok(new AccountStateChangeResponse(accountId, "INACTIVE", changed));
  }

  /** Operation {@code reactivateAccount}. */
  @Operation(
      operationId = "reactivateAccount",
      tags = {"account-archive-controller"})
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Active; changed=false when it already was; no session is created")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "400",
      description = "VALIDATION_FAILED (reason missing, blank or too long)")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "403",
      description = "FORBIDDEN")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "404",
      description = "NOT_FOUND")
  @PostMapping("/{accountId}/reactivate")
  // TRACE: US-S1-F03-004 AC-S1-F03-004-03 AC-S1-F03-004-04 BR-AUTH-36
  // TRACE: US-S2-F12-003 AC-S2-F12-003-01
  public ApiResponse<AccountStateChangeResponse> reactivate(
      @PathVariable UUID accountId, @RequestBody(required = false) AccountActionRequest request) {
    CurrentAccount admin =
        identity.current().orElseThrow(IdentityErrorCode.AUTH_REQUIRED::toException);
    permissions.require(vn.edu.hust.dmhust.modules.identity.contract.Operation.ACCOUNT_REACTIVATE);
    boolean changed = accounts.reactivate(admin.accountId(), accountId, reasonOf(request));
    return ApiResponse.ok(new AccountStateChangeResponse(accountId, "ACTIVE", changed));
  }
}
