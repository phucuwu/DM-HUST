package vn.edu.hust.dmhust.modules.student.infrastructure.web;

import io.swagger.v3.oas.annotations.Operation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.student.application.OwnProfile;
import vn.edu.hust.dmhust.modules.student.application.ProfileView;
import vn.edu.hust.dmhust.modules.student.application.SubmitProfile;
import vn.edu.hust.dmhust.platform.web.ApiResponse;

/** The student's own profile (contracts/identity-api.yaml, tag {@code me}). */
@RestController
@RequestMapping("/api/me/student-profile")
public class StudentProfileController {

  private final OwnProfile own;
  private final SubmitProfile submit;

  public StudentProfileController(OwnProfile own, SubmitProfile submit) {
    this.own = own;
    this.submit = submit;
  }

  /** Operation {@code getOwnStudentProfile}. */
  // TRACE: US-S1-F02-013 AC-S1-F02-013-06
  @Operation(operationId = "getOwnStudentProfile")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Own profile, with status and rejection reason")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "404",
      description = "Not submitted yet")
  @GetMapping
  public ApiResponse<ProfileView> get() {
    return ApiResponse.ok(own.get());
  }

  /** Operation {@code submitOwnStudentProfile}. */
  // TRACE: US-S1-F02-013 AC-S1-F02-013-02 AC-S1-F02-013-04 AC-S1-F02-013-08
  @Operation(operationId = "submitOwnStudentProfile")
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
  public ApiResponse<ProfileView> submit(@RequestBody StudentProfileRequest request) {
    return ApiResponse.ok(submit.submit(request.toInput()));
  }
}
