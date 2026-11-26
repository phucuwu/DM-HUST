package vn.edu.hust.dmhust.modules.identity.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.identity.api.response.AccountStateChangeResponse;
import vn.edu.hust.dmhust.modules.identity.application.error.IdentityErrorCode;
import vn.edu.hust.dmhust.modules.identity.contract.AccountLifecycle;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;
import vn.edu.hust.dmhust.modules.identity.contract.Permissions;
import vn.edu.hust.dmhust.platform.web.ApiResponse;

/**
 * Administrative account lifecycle operations: deactivation (archive) and reactivation (BR-AUTH-25,
 * BR-AUTH-36, BR-AUTH-68). Preserves the {@code account-archive-controller} OpenAPI tag and {@code
 * /api/admin/accounts} routes alongside {@link AdminAccountController}.
 */
@RestController
@RequestMapping("/api/admin/accounts")
@Tag(name = "account-archive-controller")
public class AccountController {

  private final IdentityQueries identity;
  private final Permissions permissions;
  private final AccountLifecycle lifecycle;

  public AccountController(
      IdentityQueries identity, Permissions permissions, AccountLifecycle lifecycle) {
    this.identity = identity;
    this.permissions = permissions;
    this.lifecycle = lifecycle;
  }

  /** Operation {@code deactivateAccount}. */
  @Operation(operationId = "deactivateAccount")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Inactive; changed=false when it already was")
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
  public ApiResponse<AccountStateChangeResponse> deactivate(@PathVariable UUID accountId) {
    CurrentAccount admin =
        identity.current().orElseThrow(IdentityErrorCode.AUTH_REQUIRED::toException);
    permissions.require(vn.edu.hust.dmhust.modules.identity.contract.Operation.ACCOUNT_DEACTIVATE);
    boolean changed = lifecycle.deactivate(admin.accountId(), accountId);
    return ApiResponse.ok(new AccountStateChangeResponse(accountId, "INACTIVE", changed));
  }

  /** Operation {@code reactivateAccount}. */
  @Operation(operationId = "reactivateAccount")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Active; changed=false when it already was; no session is created")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "403",
      description = "FORBIDDEN")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "404",
      description = "NOT_FOUND")
  @PostMapping("/{accountId}/reactivate")
  // TRACE: US-S1-F03-004 AC-S1-F03-004-03 AC-S1-F03-004-04 BR-AUTH-36
  public ApiResponse<AccountStateChangeResponse> reactivate(@PathVariable UUID accountId) {
    CurrentAccount admin =
        identity.current().orElseThrow(IdentityErrorCode.AUTH_REQUIRED::toException);
    permissions.require(vn.edu.hust.dmhust.modules.identity.contract.Operation.ACCOUNT_REACTIVATE);
    boolean changed = lifecycle.reactivate(admin.accountId(), accountId);
    return ApiResponse.ok(new AccountStateChangeResponse(accountId, "ACTIVE", changed));
  }
}
