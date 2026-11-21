package vn.edu.hust.dmhust.modules.student.infrastructure.web;

import io.swagger.v3.oas.annotations.Operation;
import java.util.UUID;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.student.application.ArchiveAccount;
import vn.edu.hust.dmhust.modules.student.application.ArchiveAccount.AccountStateChange;
import vn.edu.hust.dmhust.platform.web.ApiResponse;

/**
 * Archive (deactivate) and reactivate (contracts/student-api.yaml, tag {@code admin}). Named apart
 * from identity's {@code AdminAccountController}, which owns the password reset under the same path
 * prefix; there is no DELETE form (BR-AUTH-68).
 */
@RestController
@RequestMapping("/api/admin/accounts")
public class AccountArchiveController {

  private final ArchiveAccount archive;

  public AccountArchiveController(ArchiveAccount archive) {
    this.archive = archive;
  }

  /** Operation {@code deactivateAccount}. */
  @Operation(operationId = "deactivateAccount")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Inactive; changed=false when it already was")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "400",
      description = "VALIDATION_FAILED (missing or too long reason)")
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
  public ApiResponse<AccountStateChange> deactivate(
      @PathVariable UUID accountId,
      // Optional at the HTTP level so that the permission check comes first: a caller without the
      // permission gets 403 whatever it sent; ArchiveAccount then requires the reason.
      @RequestBody(required = false) DeactivateRequest body) {
    if (body != null) {
      body.rejectUnknownFields();
    }
    return ApiResponse.ok(archive.deactivate(accountId, body == null ? null : body.reason()));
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
  public ApiResponse<AccountStateChange> reactivate(@PathVariable UUID accountId) {
    return ApiResponse.ok(archive.reactivate(accountId));
  }
}
