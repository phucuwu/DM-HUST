package vn.edu.hust.dmhust.modules.accommodation.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.accommodation.api.response.OwnRoomAssignmentResponse;
import vn.edu.hust.dmhust.modules.accommodation.application.authorization.StudentSelfService;
import vn.edu.hust.dmhust.modules.accommodation.application.roomassignment.ReadRoomAssignmentHandler;

/** Where the notice of a move leads: the student's own assignment (US-S2-F17-002). */
@RestController
@StudentSelfService
public class MeResidencyEventController {

  private final ReadRoomAssignmentHandler assignments;

  public MeResidencyEventController(ReadRoomAssignmentHandler assignments) {
    this.assignments = assignments;
  }

  @Operation(
      operationId = "readOwnResidencyEventAssignment",
      summary = "Your own room assignment that a residency event is about")
  @ApiResponse(responseCode = "200", description = "The assignment")
  @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED")
  @ApiResponse(responseCode = "401", description = "AUTH_REQUIRED")
  @ApiResponse(responseCode = "403", description = "FORBIDDEN or PROFILE_NOT_APPROVED")
  @ApiResponse(responseCode = "404", description = "NOT_FOUND")
  // TRACE: US-S2-F17-002 AC-S2-F17-002-04 BR-AUTH-04
  @GetMapping("/api/me/residency-events/{eventId}/room-assignment")
  public vn.edu.hust.dmhust.platform.web.ApiResponse<OwnRoomAssignmentResponse> read(
      @PathVariable UUID eventId) {
    return vn.edu.hust.dmhust.platform.web.ApiResponse.ok(
        OwnRoomAssignmentResponse.from(assignments.readOwnByEvent(eventId)));
  }
}
