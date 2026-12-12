package vn.edu.hust.dmhust.modules.identity.api;

import io.swagger.v3.oas.annotations.Operation;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.identity.api.request.ChangeRolesRequest;
import vn.edu.hust.dmhust.modules.identity.api.request.CreateStaffAccountRequest;
import vn.edu.hust.dmhust.modules.identity.api.response.StaffAccountResponse;
import vn.edu.hust.dmhust.modules.identity.application.staff.ManageStaffAccountHandler;
import vn.edu.hust.dmhust.modules.identity.application.staff.ReadStaffAccountHandler;
import vn.edu.hust.dmhust.modules.identity.application.staff.StaffDirectoryPage;
import vn.edu.hust.dmhust.platform.web.ApiResponse;
import vn.edu.hust.dmhust.platform.web.PageQuery;
import vn.edu.hust.dmhust.platform.web.PageResponse;
import vn.edu.hust.dmhust.platform.web.Sortable;

/** Staff accounts for System Administrators (S2-F12 slice S6; contracts/http-api.md N-1 to N-3). */
@RestController
@RequestMapping("/api/staff-accounts")
public class StaffAccountController {

  private final ManageStaffAccountHandler manage;
  private final ReadStaffAccountHandler read;

  public StaffAccountController(ManageStaffAccountHandler manage, ReadStaffAccountHandler read) {
    this.manage = manage;
    this.read = read;
  }

  /** Operation {@code createStaffAccount} (N-1). */
  @Operation(operationId = "createStaffAccount")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "201",
      description = "Created; the temporary password is shown once (no-store)")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "400",
      description = "VALIDATION_FAILED")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "403",
      description = "FORBIDDEN")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "409",
      description = "EMAIL_ALREADY_USED")
  // TRACE: US-S2-F12-001 AC-S2-F12-001-01 AC-S2-F12-001-02
  @PostMapping
  public ResponseEntity<ApiResponse<StaffAccountResponse>> create(
      @RequestBody(required = false) CreateStaffAccountRequest request) {
    StaffAccountResponse created =
        StaffAccountResponse.created(
            manage.create(
                request == null ? null : request.fullName(),
                request == null ? null : request.email(),
                request == null ? null : request.roles()));
    return ResponseEntity.status(HttpStatus.CREATED)
        .cacheControl(CacheControl.noStore())
        .body(ApiResponse.ok(created));
  }

  /** Operation {@code changeStaffRoles} (N-2). */
  @Operation(operationId = "changeStaffRoles")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "The account's roles; changed=false when the set was unchanged")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "400",
      description = "VALIDATION_FAILED")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "403",
      description = "FORBIDDEN")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "404",
      description = "NOT_FOUND")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "409",
      description = "LAST_ADMINISTRATOR")
  // TRACE: US-S2-F12-002 AC-S2-F12-002-01 AC-S2-F12-002-02 AC-S2-F12-002-03 AC-S2-F12-002-04
  @PutMapping("/{accountId}/roles")
  public ApiResponse<StaffAccountResponse> changeRoles(
      @PathVariable UUID accountId, @RequestBody(required = false) ChangeRolesRequest request) {
    return ApiResponse.ok(
        StaffAccountResponse.rolesChanged(
            manage.changeRoles(
                accountId,
                request == null ? null : request.roles(),
                request == null ? null : request.reason())));
  }

  /** Operation {@code staffAccounts} (N-3). */
  @Operation(operationId = "staffAccounts")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "One page of Staff accounts")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "400",
      description = "VALIDATION_FAILED")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "403",
      description = "FORBIDDEN")
  // TRACE: US-S2-F12-007 AC-S2-F12-007-01 AC-S2-F12-007-02
  @GetMapping
  public ApiResponse<PageResponse<StaffAccountResponse>> directory(
      @RequestParam(required = false) String fullName,
      @RequestParam(required = false) String email,
      @RequestParam(name = "role", required = false) List<String> roles,
      @RequestParam(name = "status", required = false) List<String> statuses,
      @Sortable({"fullName"}) PageQuery page) {
    StaffDirectoryPage found =
        read.directory(
            fullName, email, roles, statuses, page.page(), page.size(), descending(page));
    return ApiResponse.ok(
        PageResponse.of(
            new PageImpl<>(found.items(), PageRequest.of(page.page(), page.size()), found.total()),
            StaffAccountResponse::listed));
  }

  /** Whether the validated sort asks for {@code fullName} descending (the only sortable key). */
  private static boolean descending(PageQuery page) {
    Sort.Order order = page.sort().getOrderFor("fullName");
    return order != null && order.isDescending();
  }
}
