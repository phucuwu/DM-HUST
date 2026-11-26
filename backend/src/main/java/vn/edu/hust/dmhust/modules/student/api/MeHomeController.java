package vn.edu.hust.dmhust.modules.student.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Set;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.student.api.response.StudentHomeResponse;
import vn.edu.hust.dmhust.modules.student.application.authorization.RequireStudent;
import vn.edu.hust.dmhust.modules.student.application.home.ReadHomeHandler;
import vn.edu.hust.dmhust.platform.web.ApiResponse;

/** The student's own home (tag {@code student-home-controller}). */
@RestController
@RequireStudent
@Tag(name = "student-home-controller")
public class MeHomeController {

  private final ReadHomeHandler read;

  public MeHomeController(ReadHomeHandler read) {
    this.read = read;
  }

  /** Operation {@code getStudentHome}: no query parameter is accepted. */
  @Operation(operationId = "getStudentHome")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Own home")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "400",
      description = "VALIDATION_FAILED (any query parameter)")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "403",
      description = "FORBIDDEN (not a Student) or PROFILE_NOT_APPROVED")
  @GetMapping("/api/me/home")
  // TRACE: US-S1-F03-006 AC-S1-F03-006-01 AC-S1-F03-006-02 BR-AUTH-04
  public ApiResponse<StudentHomeResponse> home(
      @Parameter(hidden = true) HttpServletRequest request) {
    OnlyParameters.allow(request, Set.of());
    return ApiResponse.ok(StudentHomeResponse.from(read.home()));
  }
}
