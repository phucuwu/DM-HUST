package vn.edu.hust.dmhust.modules.housing.api;

import io.swagger.v3.oas.annotations.Operation;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.housing.api.request.ChangeStaffBuildingsRequest;
import vn.edu.hust.dmhust.modules.housing.api.response.StaffBuildingAccessResponse;
import vn.edu.hust.dmhust.modules.housing.application.staffaccess.ManageStaffBuildingAccessHandler;
import vn.edu.hust.dmhust.modules.housing.application.staffaccess.ReadStaffBuildingAccessHandler;
import vn.edu.hust.dmhust.modules.housing.application.staffaccess.StaffBuildingAccessPage;
import vn.edu.hust.dmhust.platform.web.ApiResponse;
import vn.edu.hust.dmhust.platform.web.PageQuery;
import vn.edu.hust.dmhust.platform.web.PageResponse;
import vn.edu.hust.dmhust.platform.web.Sortable;

/**
 * Accommodation Staff building access (S2-F12 slice S7; contracts/http-api.md N-10, N-11). Only an
 * Accommodation Staff member calls it, never for their own assignments.
 */
@RestController
@RequestMapping("/api/staff-building-access")
public class StaffBuildingAccessController {

  private final ManageStaffBuildingAccessHandler manage;
  private final ReadStaffBuildingAccessHandler read;

  public StaffBuildingAccessController(
      ManageStaffBuildingAccessHandler manage, ReadStaffBuildingAccessHandler read) {
    this.manage = manage;
    this.read = read;
  }

  /** Operation {@code staffBuildingAccess} (N-10). */
  @Operation(operationId = "staffBuildingAccess")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "One page of Accommodation Staff with their buildings")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "400",
      description = "VALIDATION_FAILED")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "403",
      description = "FORBIDDEN")
  // TRACE: US-S2-F12-008 AC-S2-F12-008-01
  @GetMapping
  public ApiResponse<PageResponse<StaffBuildingAccessResponse>> selector(
      @RequestParam(required = false) String fullName,
      @RequestParam(required = false) String email,
      @RequestParam(name = "status", required = false) List<String> statuses,
      @RequestParam(name = "building", required = false) List<UUID> buildings,
      @Sortable({"fullName"}) PageQuery page) {
    StaffBuildingAccessPage found =
        read.selector(
            fullName, email, statuses, buildings, page.page(), page.size(), descending(page));
    return ApiResponse.ok(
        PageResponse.of(
            new PageImpl<>(found.items(), PageRequest.of(page.page(), page.size()), found.total()),
            StaffBuildingAccessResponse::listed));
  }

  /** Operation {@code changeStaffBuildings} (N-11). */
  @Operation(operationId = "changeStaffBuildings")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "The target's buildings and scope revision; changed=false when nothing changed")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "400",
      description = "VALIDATION_FAILED")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "403",
      description = "FORBIDDEN or SELF_ASSIGNMENT")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "404",
      description = "NOT_FOUND")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "409",
      description = "NOT_ACCOMMODATION_STAFF")
  // TRACE: US-S2-F12-008 AC-S2-F12-008-02 AC-S2-F12-008-03
  @PutMapping("/{accountId}")
  public ApiResponse<StaffBuildingAccessResponse> change(
      @PathVariable UUID accountId,
      @RequestBody(required = false) ChangeStaffBuildingsRequest request) {
    return ApiResponse.ok(
        StaffBuildingAccessResponse.changed(
            manage.change(
                accountId,
                request == null ? null : request.add(),
                request == null ? null : request.remove(),
                request == null ? null : request.reason())));
  }

  /** Whether the validated sort asks for {@code fullName} descending (the only sortable key). */
  private static boolean descending(PageQuery page) {
    Sort.Order order = page.sort().getOrderFor("fullName");
    return order != null && order.isDescending();
  }
}
