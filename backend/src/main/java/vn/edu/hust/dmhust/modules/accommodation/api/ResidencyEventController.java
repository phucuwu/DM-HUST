package vn.edu.hust.dmhust.modules.accommodation.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.accommodation.api.request.CorrectionBody;
import vn.edu.hust.dmhust.modules.accommodation.api.request.ReversalBody;
import vn.edu.hust.dmhust.modules.accommodation.api.response.ResidencyEventResponse;
import vn.edu.hust.dmhust.modules.accommodation.application.authorization.StaffOperation;
import vn.edu.hust.dmhust.modules.accommodation.application.residency.ManageResidencyEventHandler;

/** T-15 and T-16 of http-api.md: staff correct or reverse a recorded residency event. */
@RestController
@RequestMapping("/api/residency-events")
public class ResidencyEventController {

  private final ManageResidencyEventHandler events;

  public ResidencyEventController(ManageResidencyEventHandler events) {
    this.events = events;
  }

  @Operation(
      operationId = "correctResidencyEvent",
      summary = "Correct the effective time of an arrival, move or departure")
  @ApiResponse(responseCode = "201", description = "The CORRECTED event")
  @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED")
  @ApiResponse(responseCode = "401", description = "AUTH_REQUIRED")
  @ApiResponse(responseCode = "403", description = "FORBIDDEN or CSRF_INVALID")
  @ApiResponse(responseCode = "404", description = "NOT_FOUND")
  @ApiResponse(
      responseCode = "409",
      description =
          "RESIDENCY_EVENT_NOT_CORRECTABLE, CORRECTION_UNCHANGED, ROOM_CAPACITY_EXCEEDED,"
              + " STUDENT_ASSIGNMENT_OVERLAP, ARRIVAL_OUTSIDE_RESERVATION, REVISED_END_INVALID,"
              + " EFFECTIVE_TIME_IN_FUTURE, EFFECTIVE_TIME_OUT_OF_ORDER or CONCURRENT_RETRY")
  @StaffOperation(vn.edu.hust.dmhust.modules.identity.contract.Operation.RESIDENCY_CORRECT)
  @PostMapping("/{eventId}/corrections")
  @ResponseStatus(HttpStatus.CREATED)
  public vn.edu.hust.dmhust.platform.web.ApiResponse<ResidencyEventResponse> correct(
      @PathVariable UUID eventId, @RequestBody(required = false) CorrectionBody body) {
    CorrectionBody valid = CorrectionBody.required(body);
    return vn.edu.hust.dmhust.platform.web.ApiResponse.ok(
        ResidencyEventResponse.from(
            events.correct(eventId, valid.correctedEffectiveAt(), valid.reason())));
  }

  @Operation(
      operationId = "reverseResidencyEvent",
      summary = "Reverse an arrival, move, departure or cancellation recorded by mistake")
  @ApiResponse(responseCode = "201", description = "The REVERSED event")
  @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED")
  @ApiResponse(responseCode = "401", description = "AUTH_REQUIRED")
  @ApiResponse(responseCode = "403", description = "FORBIDDEN or CSRF_INVALID")
  @ApiResponse(responseCode = "404", description = "NOT_FOUND")
  @ApiResponse(
      responseCode = "409",
      description =
          "RESIDENCY_EVENT_NOT_CORRECTABLE, REVERSAL_BLOCKED_BY_LATER_EVENT,"
              + " ROOM_CAPACITY_EXCEEDED, STUDENT_ASSIGNMENT_OVERLAP or CONCURRENT_RETRY")
  @StaffOperation(vn.edu.hust.dmhust.modules.identity.contract.Operation.RESIDENCY_CORRECT)
  @PostMapping("/{eventId}/reversal")
  @ResponseStatus(HttpStatus.CREATED)
  public vn.edu.hust.dmhust.platform.web.ApiResponse<ResidencyEventResponse> reverse(
      @PathVariable UUID eventId, @RequestBody(required = false) ReversalBody body) {
    return vn.edu.hust.dmhust.platform.web.ApiResponse.ok(
        ResidencyEventResponse.from(events.reverse(eventId, body == null ? null : body.reason())));
  }
}
