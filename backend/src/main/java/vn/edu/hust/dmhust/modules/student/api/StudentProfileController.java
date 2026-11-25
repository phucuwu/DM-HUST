package vn.edu.hust.dmhust.modules.student.api;

import io.swagger.v3.oas.annotations.Operation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.student.application.authorization.RequireStudent;
import vn.edu.hust.dmhust.modules.student.application.profile.command.SubmitProfileHandler;
import vn.edu.hust.dmhust.modules.student.application.profile.query.OwnProfileHandler;
import vn.edu.hust.dmhust.platform.web.ApiResponse;

/** The student's own profile (contracts/identity-api.yaml, tag {@code me}). */
@RestController
@RequireStudent
@RequestMapping("/api/me/student-profile")
public class StudentProfileController {

  private final OwnProfileHandler own;
  private final SubmitProfileHandler submit;

  public StudentProfileController(OwnProfileHandler own, SubmitProfileHandler submit) {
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
    return ApiResponse.ok(ProfileView.from(own.get()));
  }

  /** Operation {@code submitOwnStudentProfile}. */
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
  // TRACE: US-S1-F02-013 AC-S1-F02-013-02 AC-S1-F02-013-04 AC-S1-F02-013-08
  public ApiResponse<ProfileView> submit(@RequestBody StudentProfileRequest request) {
    return ApiResponse.ok(ProfileView.from(submit.submit(request.toInput())));
  }
}
