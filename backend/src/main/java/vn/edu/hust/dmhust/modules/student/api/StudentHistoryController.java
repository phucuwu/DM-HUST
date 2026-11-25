package vn.edu.hust.dmhust.modules.student.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Set;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.student.application.authorization.RequireStudent;
import vn.edu.hust.dmhust.modules.student.application.history.query.ReadOwnHistoryHandler;
import vn.edu.hust.dmhust.platform.web.ApiResponse;
import vn.edu.hust.dmhust.platform.web.PageQuery;
import vn.edu.hust.dmhust.platform.web.PageResponse;

/**
 * The student's own profile history (contracts/student-api.yaml, tag {@code me}). Available in
 * every profile state (approved D-6d): the pre-approval allowlist admits it (S1-F02 T100,
 * 11-approval-record.md R-1). Only {@code page} and {@code size} are accepted.
 */
@RestController
@RequireStudent
public class StudentHistoryController {

  private final ReadOwnHistoryHandler history;

  public StudentHistoryController(ReadOwnHistoryHandler history) {
    this.history = history;
  }

  /** Operation {@code getOwnProfileHistory}. */
  @Operation(operationId = "getOwnProfileHistory")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Paginated history (may be empty), newest first")
  @GetMapping("/api/me/student-profile/history")
  // TRACE: US-S1-F03-009 AC-S1-F03-009-04 AC-S1-F03-009-05 BR-AUTH-04
  public ApiResponse<PageResponse<HistoryEntryResponse>> history(
      @Parameter(hidden = true) HttpServletRequest request, PageQuery page) {
    OnlyParameters.allow(request, Set.of("page", "size"));
    return ApiResponse.ok(
        PageResponse.of(history.read(page.page(), page.size()).map(HistoryEntryResponse::from)));
  }
}
