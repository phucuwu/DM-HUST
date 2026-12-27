package vn.edu.hust.dmhust.modules.accommodation.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.accommodation.api.response.OverstayConflictResponse;
import vn.edu.hust.dmhust.modules.accommodation.api.response.RoomAssignmentResponse;
import vn.edu.hust.dmhust.modules.accommodation.application.authorization.StaffOperation;
import vn.edu.hust.dmhust.modules.accommodation.application.roomassignment.ReadStaffAssignmentHandler;
import vn.edu.hust.dmhust.platform.web.PageQuery;
import vn.edu.hust.dmhust.platform.web.PageResponse;
import vn.edu.hust.dmhust.platform.web.Sortable;

/** T-12 to T-14 of http-api.md: the work lists staff review in their buildings. */
@RestController
public class ResidencyReviewController {

  private final ReadStaffAssignmentHandler assignments;

  public ResidencyReviewController(ReadStaffAssignmentHandler assignments) {
    this.assignments = assignments;
  }

  @Operation(
      operationId = "listNoShowReview",
      summary = "Allocated assignments whose reservation ended without an arrival")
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
      description = "reservedUntil, then ,asc or ,desc; default reservedUntil,asc",
      schema = @Schema(type = "string"))
  @ApiResponse(responseCode = "200", description = "A page of assignments")
  @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED")
  @ApiResponse(responseCode = "401", description = "AUTH_REQUIRED")
  @ApiResponse(responseCode = "403", description = "FORBIDDEN")
  @StaffOperation(vn.edu.hust.dmhust.modules.identity.contract.Operation.NO_SHOW_LIST_READ)
  @GetMapping("/api/no-show-review")
  public vn.edu.hust.dmhust.platform.web.ApiResponse<PageResponse<RoomAssignmentResponse>> noShows(
      @Parameter(hidden = true) @Sortable("reservedUntil") PageQuery page) {
    return vn.edu.hust.dmhust.platform.web.ApiResponse.ok(
        PageResponse.of(assignments.noShows(page.pageable()), RoomAssignmentResponse::from));
  }

  @Operation(
      operationId = "listOverstayConflicts",
      summary = "Rooms where an overstaying resident blocks a later reservation")
  @Parameter(
      name = "page",
      in = ParameterIn.QUERY,
      schema = @Schema(type = "integer", minimum = "0", defaultValue = "0"))
  @Parameter(
      name = "size",
      in = ParameterIn.QUERY,
      schema = @Schema(type = "integer", minimum = "1", maximum = "100", defaultValue = "20"))
  @ApiResponse(responseCode = "200", description = "A page of rooms")
  @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED")
  @ApiResponse(responseCode = "401", description = "AUTH_REQUIRED")
  @ApiResponse(responseCode = "403", description = "FORBIDDEN")
  @StaffOperation(vn.edu.hust.dmhust.modules.identity.contract.Operation.ASSIGNMENT_READ)
  @GetMapping("/api/overstay-conflicts")
  public vn.edu.hust.dmhust.platform.web.ApiResponse<PageResponse<OverstayConflictResponse>>
      overstayConflicts(@Parameter(hidden = true) PageQuery page) {
    return vn.edu.hust.dmhust.platform.web.ApiResponse.ok(
        PageResponse.of(
            assignments.overstayConflicts(page.pageable()), OverstayConflictResponse::from));
  }

  @Operation(
      operationId = "listEnrollmentReview",
      summary = "Allocated assignments whose student is no longer STUDYING")
  @Parameter(
      name = "page",
      in = ParameterIn.QUERY,
      schema = @Schema(type = "integer", minimum = "0", defaultValue = "0"))
  @Parameter(
      name = "size",
      in = ParameterIn.QUERY,
      schema = @Schema(type = "integer", minimum = "1", maximum = "100", defaultValue = "20"))
  @ApiResponse(responseCode = "200", description = "A page of assignments")
  @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED")
  @ApiResponse(responseCode = "401", description = "AUTH_REQUIRED")
  @ApiResponse(responseCode = "403", description = "FORBIDDEN")
  @StaffOperation(vn.edu.hust.dmhust.modules.identity.contract.Operation.ASSIGNMENT_READ)
  @GetMapping("/api/enrollment-review")
  public vn.edu.hust.dmhust.platform.web.ApiResponse<PageResponse<RoomAssignmentResponse>>
      enrollmentReview(@Parameter(hidden = true) PageQuery page) {
    return vn.edu.hust.dmhust.platform.web.ApiResponse.ok(
        PageResponse.of(
            assignments.enrollmentReview(page.pageable()), RoomAssignmentResponse::from));
  }
}
