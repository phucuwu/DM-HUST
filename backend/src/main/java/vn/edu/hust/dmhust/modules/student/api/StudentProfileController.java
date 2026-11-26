package vn.edu.hust.dmhust.modules.student.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.student.api.request.ApproveRequest;
import vn.edu.hust.dmhust.modules.student.api.request.RejectProfileRequest;
import vn.edu.hust.dmhust.modules.student.api.response.ProfileResponse;
import vn.edu.hust.dmhust.modules.student.application.authorization.RequireOperation;
import vn.edu.hust.dmhust.modules.student.application.studentprofile.ManageStudentProfileHandler;
import vn.edu.hust.dmhust.modules.student.application.studentprofile.ReadStudentProfileHandler;
import vn.edu.hust.dmhust.platform.web.ApiError;
import vn.edu.hust.dmhust.platform.web.ApiResponse;
import vn.edu.hust.dmhust.platform.web.InvalidRequestException;
import vn.edu.hust.dmhust.platform.web.PageQuery;
import vn.edu.hust.dmhust.platform.web.PageResponse;

/**
 * The Housing Manager's profile review queue and decisions (tag {@code profile-review-controller}).
 */
@RestController
@RequireOperation(vn.edu.hust.dmhust.modules.identity.contract.Operation.STUDENT_PROFILE_REVIEW)
@RequestMapping("/api/student-profiles")
@Tag(name = "profile-review-controller")
public class StudentProfileController {

  private final ReadStudentProfileHandler read;
  private final ManageStudentProfileHandler manage;

  public StudentProfileController(
      ReadStudentProfileHandler read, ManageStudentProfileHandler manage) {
    this.read = read;
    this.manage = manage;
  }

  /** Operation {@code listProfilesForReview}: {@code status=PENDING} only. */
  // TRACE: US-S1-F02-013 AC-S1-F02-013-11 AC-S1-F02-013-07
  @Operation(operationId = "listProfilesForReview")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "PENDING profiles, oldest first, paginated")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "403",
      description = "FORBIDDEN")
  @GetMapping
  public ApiResponse<PageResponse<ProfileResponse>> list(
      @RequestParam(name = "status", required = false) String status, PageQuery page) {
    if (!"PENDING".equals(status)) {
      throw new InvalidRequestException(
          List.of(new ApiError.FieldError("status", "NOT_ALLOWED", "Must be PENDING.")));
    }
    return ApiResponse.ok(
        PageResponse.of(read.listPending(page.page(), page.size()).map(ProfileResponse::from)));
  }

  /** Operation {@code approveProfile}. */
  // TRACE: US-S1-F02-013 AC-S1-F02-013-05 AC-S1-F02-013-07 AC-S1-F02-013-09
  @Operation(operationId = "approveProfile")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "APPROVED")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "403",
      description = "FORBIDDEN")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "409",
      description = "PROFILE_VERSION_CONFLICT or PROFILE_STATE_CONFLICT")
  @PostMapping("/{accountId}/approve")
  public ApiResponse<ProfileResponse> approve(
      @PathVariable UUID accountId, @RequestBody ApproveRequest request) {
    return ApiResponse.ok(ProfileResponse.from(manage.approve(accountId, request.version(), null)));
  }

  /** Operation {@code rejectProfile}. */
  @Operation(operationId = "rejectProfile")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "REJECTED")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "400",
      description = "VALIDATION_FAILED (missing reason)")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "403",
      description = "FORBIDDEN")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "409",
      description = "PROFILE_VERSION_CONFLICT or PROFILE_STATE_CONFLICT")
  @PostMapping("/{accountId}/reject")
  // TRACE: US-S1-F02-013 AC-S1-F02-013-06 AC-S1-F02-013-07 AC-S1-F02-013-09
  public ApiResponse<ProfileResponse> reject(
      @PathVariable UUID accountId, @RequestBody RejectProfileRequest request) {
    return ApiResponse.ok(
        ProfileResponse.from(manage.reject(accountId, request.version(), request.reason())));
  }
}
