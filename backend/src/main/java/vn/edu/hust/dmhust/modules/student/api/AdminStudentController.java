package vn.edu.hust.dmhust.modules.student.api;

import io.swagger.v3.oas.annotations.Operation;
import java.util.UUID;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.student.application.authorization.RequireOperation;
import vn.edu.hust.dmhust.modules.student.application.profile.command.CorrectProfileHandler;
import vn.edu.hust.dmhust.platform.web.ApiResponse;

/** A System Administrator's profile correction (contracts/student-api.yaml, tag {@code admin}). */
@RestController
@RequireOperation(vn.edu.hust.dmhust.modules.identity.contract.Operation.STUDENT_PROFILE_CORRECT)
@RequestMapping("/api/admin/students")
public class AdminStudentController {

  private final CorrectProfileHandler correct;

  public AdminStudentController(CorrectProfileHandler correct) {
    this.correct = correct;
  }

  /** Operation {@code correctStudentProfile}. */
  @Operation(operationId = "correctStudentProfile")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Corrected (or unchanged no-op); the full StudentProfileView")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "400",
      description = "VALIDATION_FAILED, including studentId or phone in the body")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "403",
      description = "FORBIDDEN (not a System Administrator)")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "404",
      description = "NOT_FOUND")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "409",
      description = "EMAIL_ALREADY_USED, PROFILE_STATE_CONFLICT or PROFILE_VERSION_CONFLICT")
  @PatchMapping("/{accountId}")
  // TRACE: US-S1-F03-007 AC-S1-F03-007-01
  // TRACE: US-S1-F03-002 AC-S1-F03-002-03 AC-S1-F03-002-04 AC-S1-F03-002-09
  public ApiResponse<StudentProfileView> correct(
      @PathVariable UUID accountId, @RequestBody ProfileCorrectionRequest request) {
    return ApiResponse.ok(
        StudentProfileView.from(correct.correct(accountId, request.version(), request.changes())));
  }
}
