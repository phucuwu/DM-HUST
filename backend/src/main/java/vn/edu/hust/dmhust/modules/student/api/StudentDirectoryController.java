package vn.edu.hust.dmhust.modules.student.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.student.application.directory.query.ReadStudentProfileHandler;
import vn.edu.hust.dmhust.modules.student.application.directory.query.SearchStudentsHandler;
import vn.edu.hust.dmhust.platform.web.ApiResponse;
import vn.edu.hust.dmhust.platform.web.PageResponse;

/** Staff reads of students (contracts/student-api.yaml, tag {@code students}). */
@RestController
@RequestMapping("/api/students")
public class StudentDirectoryController {

  private final SearchStudentsHandler search;
  private final ReadStudentProfileHandler read;

  public StudentDirectoryController(SearchStudentsHandler search, ReadStudentProfileHandler read) {
    this.search = search;
    this.read = read;
  }

  /** Operation {@code searchStudents}. */
  @Operation(operationId = "searchStudents")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Page of StudentProfileView (fields per role); empty page when nothing matches")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "400",
      description = "VALIDATION_FAILED")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "403",
      description = "FORBIDDEN (a Student, or a filter on a field the role cannot see)")
  @GetMapping
  // TRACE: US-S1-F03-007 AC-S1-F03-007-01
  // TRACE: US-S1-F03-003 AC-S1-F03-003-01 AC-S1-F03-003-03 AC-S1-F03-003-06
  public ApiResponse<PageResponse<StudentProfileView>> search(
      @Parameter(hidden = true) HttpServletRequest request) {
    Map<String, List<String>> params = new LinkedHashMap<>();
    request.getParameterMap().forEach((name, values) -> params.put(name, Arrays.asList(values)));
    return ApiResponse.ok(PageResponse.of(search.search(params).map(StudentProfileView::from)));
  }

  /** Operation {@code getStudentProfile}. */
  @Operation(operationId = "getStudentProfile")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Fields per role (absent, not null, when hidden)")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "403",
      description = "FORBIDDEN, before any lookup")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "404",
      description = "NOT_FOUND (unknown id, Staff account, or a state the role may not see)")
  @GetMapping("/{accountId}")
  // TRACE: US-S1-F03-005 AC-S1-F03-005-04 AC-S1-F03-005-05 AC-S1-F03-002-01
  public ApiResponse<StudentProfileView> get(@PathVariable UUID accountId) {
    return ApiResponse.ok(StudentProfileView.from(read.read(accountId)));
  }
}
