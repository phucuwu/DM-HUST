package vn.edu.hust.dmhust.modules.student.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.servlet.http.HttpServletRequest;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.student.api.request.CorrectionRequestInput;
import vn.edu.hust.dmhust.modules.student.api.request.StudentProfileRequest;
import vn.edu.hust.dmhust.modules.student.api.response.CorrectionRequestResponse;
import vn.edu.hust.dmhust.modules.student.api.response.HistoryEntryResponse;
import vn.edu.hust.dmhust.modules.student.api.response.ProfileResponse;
import vn.edu.hust.dmhust.modules.student.application.authorization.RequireStudent;
import vn.edu.hust.dmhust.modules.student.application.correctionrequest.ManageCorrectionRequestHandler;
import vn.edu.hust.dmhust.modules.student.application.correctionrequest.ReadCorrectionRequestHandler;
import vn.edu.hust.dmhust.modules.student.application.studentprofile.ManageStudentProfileHandler;
import vn.edu.hust.dmhust.modules.student.application.studentprofile.ReadStudentProfileHandler;
import vn.edu.hust.dmhust.platform.web.ApiResponse;
import vn.edu.hust.dmhust.platform.web.PageQuery;
import vn.edu.hust.dmhust.platform.web.PageResponse;

/** The signed-in student's own profile, change history, and correction requests. */
@RestController
@RequireStudent
@RequestMapping("/api/me/student-profile")
public class MeStudentProfileController {

  private final ReadStudentProfileHandler readProfile;
  private final ManageStudentProfileHandler manageProfile;
  private final ReadCorrectionRequestHandler readCorrectionRequests;
  private final ManageCorrectionRequestHandler manageCorrectionRequests;

  public MeStudentProfileController(
      ReadStudentProfileHandler readProfile,
      ManageStudentProfileHandler manageProfile,
      ReadCorrectionRequestHandler readCorrectionRequests,
      ManageCorrectionRequestHandler manageCorrectionRequests) {
    this.readProfile = readProfile;
    this.manageProfile = manageProfile;
    this.readCorrectionRequests = readCorrectionRequests;
    this.manageCorrectionRequests = manageCorrectionRequests;
  }

  /** Operation {@code getOwnStudentProfile}. */
  // TRACE: US-S1-F02-013 AC-S1-F02-013-06
  @Operation(
      operationId = "getOwnStudentProfile",
      tags = {"student-profile-controller"})
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Own profile, with status and rejection reason")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "404",
      description = "Not submitted yet")
  @GetMapping
  public ApiResponse<ProfileResponse> get() {
    return ApiResponse.ok(ProfileResponse.from(readProfile.own()));
  }

  /** Operation {@code submitOwnStudentProfile}. */
  @Operation(
      operationId = "submitOwnStudentProfile",
      tags = {"student-profile-controller"})
  @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Saved")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "400",
      description = "VALIDATION_FAILED")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "403",
      description = "Not a Student account, or a forbidden change after approval")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "409",
      description = "STUDENT_ID_TAKEN")
  @PutMapping
  // TRACE: US-S1-F02-013 AC-S1-F02-013-02 AC-S1-F02-013-04 AC-S1-F02-013-08
  public ApiResponse<ProfileResponse> submit(@RequestBody StudentProfileRequest request) {
    return ApiResponse.ok(ProfileResponse.from(manageProfile.submit(request.toInput())));
  }

  /** Operation {@code getOwnProfileHistory}. */
  @Operation(
      operationId = "getOwnProfileHistory",
      tags = {"student-history-controller"})
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Paginated history (may be empty), newest first")
  @GetMapping("/history")
  // TRACE: US-S1-F03-009 AC-S1-F03-009-04 AC-S1-F03-009-05 BR-AUTH-04
  public ApiResponse<PageResponse<HistoryEntryResponse>> history(
      @Parameter(hidden = true) HttpServletRequest request, PageQuery page) {
    OnlyParameters.allow(request, Set.of("page", "size"));
    return ApiResponse.ok(
        PageResponse.of(
            manageProfile
                .readOwnHistory(page.page(), page.size())
                .map(HistoryEntryResponse::from)));
  }

  /** Operation {@code submitCorrectionRequest}. */
  @Operation(
      operationId = "submitCorrectionRequest",
      tags = {"correction-request-controller"})
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "201",
      description = "Stored as OPEN; the profile is unchanged")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "400",
      description = "VALIDATION_FAILED")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "403",
      description = "FORBIDDEN (not a Student) or PROFILE_NOT_APPROVED")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "409",
      description = "CORRECTION_REQUEST_ALREADY_OPEN")
  @PostMapping("/correction-requests")
  // TRACE: US-S1-F03-008 AC-S1-F03-008-01 AC-S1-F03-008-02 AC-S1-F03-008-03
  public ResponseEntity<ApiResponse<CorrectionRequestResponse>> submitCorrection(
      @RequestBody CorrectionRequestInput input) {
    Map<String, Object> raw = input.changes();
    Map<String, Object> changes = raw == null ? new LinkedHashMap<>() : new LinkedHashMap<>(raw);
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(
            ApiResponse.ok(
                CorrectionRequestResponse.from(
                    manageCorrectionRequests.submit(changes, input.reason()))));
  }

  /** Operation {@code listOwnCorrectionRequests}. */
  @Operation(
      operationId = "listOwnCorrectionRequests",
      tags = {"correction-request-controller"})
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Own requests only, newest first")
  @GetMapping("/correction-requests")
  // TRACE: US-S1-F03-008 AC-S1-F03-008-09 BR-AUTH-04
  public ApiResponse<PageResponse<CorrectionRequestResponse>> ownCorrections(
      @Parameter(hidden = true) HttpServletRequest request, PageQuery page) {
    OnlyParameters.allow(request, Set.of("page", "size"));
    return ApiResponse.ok(
        PageResponse.of(
            readCorrectionRequests
                .own(page.page(), page.size())
                .map(CorrectionRequestResponse::from)));
  }
}
