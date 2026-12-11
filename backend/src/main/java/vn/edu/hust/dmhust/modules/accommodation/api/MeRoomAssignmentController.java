package vn.edu.hust.dmhust.modules.accommodation.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.accommodation.api.response.OwnRoomAssignmentResponse;
import vn.edu.hust.dmhust.modules.accommodation.application.authorization.StudentSelfService;
import vn.edu.hust.dmhust.modules.accommodation.application.roomassignment.ReadRoomAssignmentHandler;
import vn.edu.hust.dmhust.platform.web.PageQuery;
import vn.edu.hust.dmhust.platform.web.PageResponse;
import vn.edu.hust.dmhust.platform.web.Sortable;

/** S-1 and S-2 of http-api.md v1: a student's own room assignments (US-S2-F14-008). */
@RestController
@StudentSelfService
@RequestMapping("/api/me/room-assignments")
public class MeRoomAssignmentController {

  private final ReadRoomAssignmentHandler assignments;

  public MeRoomAssignmentController(ReadRoomAssignmentHandler assignments) {
    this.assignments = assignments;
  }

  @Operation(
      operationId = "listOwnRoomAssignments",
      summary = "Your own room assignments; default sort startDate,desc")
  @Parameter(
      name = "page",
      in = ParameterIn.QUERY,
      schema = @Schema(type = "integer", minimum = "0", defaultValue = "0"))
  @Parameter(
      name = "size",
      in = ParameterIn.QUERY,
      schema = @Schema(type = "integer", minimum = "1", maximum = "100", defaultValue = "20"))
  @Parameter(
      name = "sort",
      in = ParameterIn.QUERY,
      description = "startDate or createdAt, then ,asc or ,desc; default startDate,desc",
      schema = @Schema(type = "string"))
  @ApiResponse(responseCode = "200", description = "A page of your assignments")
  @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED")
  @ApiResponse(responseCode = "401", description = "AUTH_REQUIRED")
  @ApiResponse(responseCode = "403", description = "FORBIDDEN or PROFILE_NOT_APPROVED")
  @GetMapping
  public vn.edu.hust.dmhust.platform.web.ApiResponse<PageResponse<OwnRoomAssignmentResponse>> list(
      @Parameter(hidden = true) @Sortable({"startDate", "createdAt"}) PageQuery page) {
    return vn.edu.hust.dmhust.platform.web.ApiResponse.ok(
        PageResponse.of(assignments.listOwn(page.pageable()), OwnRoomAssignmentResponse::from));
  }

  @Operation(operationId = "readOwnRoomAssignment", summary = "One of your own room assignments")
  @ApiResponse(responseCode = "200", description = "The assignment")
  @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED")
  @ApiResponse(responseCode = "401", description = "AUTH_REQUIRED")
  @ApiResponse(responseCode = "403", description = "FORBIDDEN or PROFILE_NOT_APPROVED")
  @ApiResponse(responseCode = "404", description = "NOT_FOUND")
  @GetMapping("/{assignmentId}")
  public vn.edu.hust.dmhust.platform.web.ApiResponse<OwnRoomAssignmentResponse> read(
      @PathVariable UUID assignmentId) {
    return vn.edu.hust.dmhust.platform.web.ApiResponse.ok(
        OwnRoomAssignmentResponse.from(assignments.readOwn(assignmentId)));
  }
}
