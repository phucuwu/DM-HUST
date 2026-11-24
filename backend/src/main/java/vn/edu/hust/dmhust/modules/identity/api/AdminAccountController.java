package vn.edu.hust.dmhust.modules.identity.api;

import io.swagger.v3.oas.annotations.Operation;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.identity.application.account.command.ResetPasswordHandler;
import vn.edu.hust.dmhust.platform.web.ApiResponse;

/** The {@code admin} operations of contracts/identity-api.yaml owned by S1-F02. */
@RestController
@RequestMapping("/api/admin/accounts")
public class AdminAccountController {

  private final ResetPasswordHandler resetPassword;

  public AdminAccountController(ResetPasswordHandler resetPassword) {
    this.resetPassword = resetPassword;
  }

  /** Operation {@code resetPassword}: the temporary password is in this response only. */
  // TRACE: US-S1-F02-012 AC-S1-F02-012-04 AC-S1-F02-012-05
  @Operation(operationId = "resetPassword")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Temporary password, shown once (no-store)")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "403",
      description = "FORBIDDEN")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "404",
      description = "No such account")
  @PostMapping("/{accountId}/password-reset")
  public ResponseEntity<ApiResponse<Map<String, String>>> resetPassword(
      @PathVariable UUID accountId) {
    String temporary = resetPassword.reset(accountId);
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .body(ApiResponse.ok(Map.of("temporaryPassword", temporary)));
  }
}
