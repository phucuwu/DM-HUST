package vn.edu.hust.dmhust.modules.accommodation.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.accommodation.api.request.AllocateRoomBody;
import vn.edu.hust.dmhust.modules.accommodation.api.response.RoomAssignmentResponse;
import vn.edu.hust.dmhust.modules.accommodation.application.allocation.ManageRoomAssignmentHandler;
import vn.edu.hust.dmhust.modules.accommodation.application.authorization.StaffOperation;

/** Staff commands on room assignments. S3 ships T-2 of http-api.md, the allocation. */
@RestController
@RequestMapping("/api/room-assignments")
public class RoomAssignmentController {

  private final ManageRoomAssignmentHandler assignments;

  public RoomAssignmentController(ManageRoomAssignmentHandler assignments) {
    this.assignments = assignments;
  }

  @Operation(
      operationId = "allocateRoom",
      summary = "Allocate a room to the first ranked applicant who qualifies for it")
  @ApiResponse(
      responseCode = "201",
      description = "The new ALLOCATED assignment",
      headers = @Header(name = "Location", schema = @Schema(type = "string")),
      useReturnTypeSchema = true)
  @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED")
  @ApiResponse(responseCode = "401", description = "AUTH_REQUIRED")
  @ApiResponse(responseCode = "403", description = "FORBIDDEN or CSRF_INVALID")
  @ApiResponse(responseCode = "404", description = "NOT_FOUND")
  @ApiResponse(
      responseCode = "409",
      description =
          "CANDIDATE_OUT_OF_ORDER, APPLICATION_REVISION_CHANGED, APPLICATION_NOT_APPROVED,"
              + " APPLICATION_ALREADY_ALLOCATED, ALLOCATION_CLOSED, STUDENT_NOT_STUDYING,"
              + " STUDENT_ACCOUNT_INACTIVE, ALLOCATION_HELD, ROOM_NOT_ALLOCATABLE,"
              + " ROOM_CAPACITY_EXCEEDED, STUDENT_ASSIGNMENT_OVERLAP or CONCURRENT_RETRY")
  // TRACE: US-S2-F14-001 AC-S2-F14-001-01 AC-S2-F14-001-10
  @StaffOperation(vn.edu.hust.dmhust.modules.identity.contract.Operation.ROOM_ALLOCATE)
  @PostMapping
  public ResponseEntity<vn.edu.hust.dmhust.platform.web.ApiResponse<RoomAssignmentResponse>>
      allocate(@RequestBody(required = false) AllocateRoomBody body) {
    AllocateRoomBody valid = AllocateRoomBody.required(body);
    RoomAssignmentResponse created =
        RoomAssignmentResponse.from(
            assignments.allocate(
                valid.roomId(), valid.applicationId(), valid.applicationRevision()));
    return ResponseEntity.created(URI.create("/api/room-assignments/" + created.id()))
        .body(vn.edu.hust.dmhust.platform.web.ApiResponse.ok(created));
  }
}
