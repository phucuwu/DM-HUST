package vn.edu.hust.dmhust.modules.identity.api;

import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.identity.api.request.ChangePasswordRequest;
import vn.edu.hust.dmhust.modules.identity.api.response.MeResponse;
import vn.edu.hust.dmhust.modules.identity.application.account.ManageAccountHandler;
import vn.edu.hust.dmhust.modules.identity.application.account.ReadAccountHandler;
import vn.edu.hust.dmhust.modules.identity.application.error.IdentityErrorCode;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;
import vn.edu.hust.dmhust.platform.web.ApiResponse;

/** The {@code me} operations of contracts/identity-api.yaml: the caller's own account. */
@RestController
@RequestMapping("/api/me")
public class MeController {

  private final IdentityQueries identity;
  private final ReadAccountHandler readAccounts;
  private final ManageAccountHandler manageAccounts;

  public MeController(
      IdentityQueries identity,
      ReadAccountHandler readAccounts,
      ManageAccountHandler manageAccounts) {
    this.identity = identity;
    this.readAccounts = readAccounts;
    this.manageAccounts = manageAccounts;
  }

  /** Operation {@code changePassword}: other sessions end; this one continues. */
  // TRACE: US-S1-F02-012 AC-S1-F02-012-01 AC-S1-F02-012-02 AC-S1-F02-012-03
  @Operation(operationId = "changePassword")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "204",
      description = "Changed; the other sessions ended")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "400",
      description = "VALIDATION_FAILED")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "401",
      description = "AUTH_REQUIRED")
  @PostMapping("/password")
  public ResponseEntity<Void> changePassword(@RequestBody ChangePasswordRequest request) {
    manageAccounts.changePassword(request.currentPassword(), request.newPassword());
    return ResponseEntity.noContent().build();
  }

  /** Operation {@code getMe}. */
  // TRACE: US-S1-F02-011 AC-S1-F02-011-01 AC-S1-F02-011-06
  @Operation(operationId = "getMe")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "The signed-in account")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "401",
      description = "AUTH_REQUIRED")
  @GetMapping
  public ApiResponse<MeResponse> getMe() {
    CurrentAccount account =
        identity.current().orElseThrow(IdentityErrorCode.AUTH_REQUIRED::toException);
    return ApiResponse.ok(MeResponse.of(readAccounts.describe(account.accountId())));
  }
}
