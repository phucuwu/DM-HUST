package vn.edu.hust.dmhust.modules.accommodation.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.accommodation.api.request.CancellationRequestBody;
import vn.edu.hust.dmhust.modules.accommodation.api.response.OwnCancellationRequestResponse;
import vn.edu.hust.dmhust.modules.accommodation.application.authorization.StudentSelfService;
import vn.edu.hust.dmhust.modules.accommodation.application.cancellationrequest.ManageCancellationRequestHandler;

/** S-3 and S-4 of http-api.md v1: a student's own cancellation requests (US-S2-F14-004). */
@RestController
@StudentSelfService
public class MeCancellationRequestController {

  private final ManageCancellationRequestHandler requests;

  public MeCancellationRequestController(ManageCancellationRequestHandler requests) {
    this.requests = requests;
  }

  @Operation(
      operationId = "submitOwnCancellationRequest",
      summary = "Request cancellation of your own allocated assignment before arrival")
  @ApiResponse(responseCode = "201", description = "The PENDING request")
  @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED")
  @ApiResponse(responseCode = "401", description = "AUTH_REQUIRED")
  @ApiResponse(
      responseCode = "403",
      description = "FORBIDDEN, PROFILE_NOT_APPROVED or CSRF_INVALID")
  @ApiResponse(responseCode = "404", description = "NOT_FOUND")
  @ApiResponse(
      responseCode = "409",
      description = "CANCELLATION_REQUEST_PENDING, ASSIGNMENT_STATE_CONFLICT or CONCURRENT_RETRY")
  @PostMapping("/api/me/room-assignments/{assignmentId}/cancellation-requests")
  @ResponseStatus(HttpStatus.CREATED)
  public vn.edu.hust.dmhust.platform.web.ApiResponse<OwnCancellationRequestResponse> submit(
      @PathVariable UUID assignmentId,
      @RequestBody(required = false) CancellationRequestBody body) {
    return vn.edu.hust.dmhust.platform.web.ApiResponse.ok(
        OwnCancellationRequestResponse.from(
            requests.submit(assignmentId, body == null ? null : body.reason())));
  }

  @Operation(
      operationId = "withdrawOwnCancellationRequest",
      summary = "Withdraw your own pending cancellation request")
  @ApiResponse(responseCode = "200", description = "The WITHDRAWN request")
  @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED")
  @ApiResponse(responseCode = "401", description = "AUTH_REQUIRED")
  @ApiResponse(
      responseCode = "403",
      description = "FORBIDDEN, PROFILE_NOT_APPROVED or CSRF_INVALID")
  @ApiResponse(responseCode = "404", description = "NOT_FOUND")
  @ApiResponse(
      responseCode = "409",
      description = "CANCELLATION_REQUEST_STATE_CONFLICT or CONCURRENT_RETRY")
  @PostMapping("/api/me/cancellation-requests/{requestId}/withdraw")
  public vn.edu.hust.dmhust.platform.web.ApiResponse<OwnCancellationRequestResponse> withdraw(
      @PathVariable UUID requestId) {
    return vn.edu.hust.dmhust.platform.web.ApiResponse.ok(
        OwnCancellationRequestResponse.from(requests.withdraw(requestId)));
  }
}
