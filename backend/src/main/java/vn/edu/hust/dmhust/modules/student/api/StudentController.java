package vn.edu.hust.dmhust.modules.student.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.servlet.http.HttpServletRequest;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.student.api.request.ProfileCorrectionRequest;
import vn.edu.hust.dmhust.modules.student.api.response.StudentProfileResponse;
import vn.edu.hust.dmhust.modules.student.application.authorization.RequireOperation;
import vn.edu.hust.dmhust.modules.student.application.student.ManageStudentHandler;
import vn.edu.hust.dmhust.modules.student.application.student.ReadStudentHandler;
import vn.edu.hust.dmhust.platform.web.ApiResponse;
import vn.edu.hust.dmhust.platform.web.PageResponse;

/** Staff reads of students and System Administrator profile corrections. */
@RestController
public class StudentController {

  private final ReadStudentHandler read;
  private final ManageStudentHandler manage;

  public StudentController(ReadStudentHandler read, ManageStudentHandler manage) {
    this.read = read;
    this.manage = manage;
  }

  /** Operation {@code searchStudents}. */
  @Operation(
      operationId = "searchStudents",
      tags = {"student-directory-controller"})
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Page of StudentProfileView (fields per role); empty page when nothing matches")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "400",
      description = "VALIDATION_FAILED")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "403",
      description = "FORBIDDEN (a Student, or a filter on a field the role cannot see)")
  @GetMapping("/api/students")
  // TRACE: US-S1-F03-007 AC-S1-F03-007-01
  // TRACE: US-S1-F03-003 AC-S1-F03-003-01 AC-S1-F03-003-03 AC-S1-F03-003-06
  public ApiResponse<PageResponse<StudentProfileResponse>> search(
      @Parameter(hidden = true) HttpServletRequest request) {
    return ApiResponse.ok(
        PageResponse.of(
            read.search(StudentSearchQueryParser.parse(request.getParameterMap()))
                .map(StudentProfileResponse::from)));
  }

  /** Operation {@code getStudentProfile}. */
  @Operation(
      operationId = "getStudentProfile",
      tags = {"student-directory-controller"})
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Fields per role (absent, not null, when hidden)")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "403",
      description = "FORBIDDEN, before any lookup")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "404",
      description = "NOT_FOUND (unknown id, Staff account, or a state the role may not see)")
  @GetMapping("/api/students/{accountId}")
  // TRACE: US-S1-F03-005 AC-S1-F03-005-04 AC-S1-F03-005-05 AC-S1-F03-002-01
  public ApiResponse<StudentProfileResponse> get(@PathVariable UUID accountId) {
    return ApiResponse.ok(StudentProfileResponse.from(read.read(accountId)));
  }

  /** Operation {@code correctStudentProfile}. */
  @Operation(
      operationId = "correctStudentProfile",
      tags = {"admin-student-controller"})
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
  @RequireOperation(vn.edu.hust.dmhust.modules.identity.contract.Operation.STUDENT_PROFILE_CORRECT)
  @PatchMapping("/api/admin/students/{accountId}")
  // TRACE: US-S1-F03-007 AC-S1-F03-007-01
  // TRACE: US-S1-F03-002 AC-S1-F03-002-03 AC-S1-F03-002-04 AC-S1-F03-002-09
  public ApiResponse<StudentProfileResponse> correct(
      @PathVariable UUID accountId, @RequestBody ProfileCorrectionRequest request) {
    return ApiResponse.ok(
        StudentProfileResponse.from(
            manage.correct(accountId, request.version(), request.changes())));
  }
}
