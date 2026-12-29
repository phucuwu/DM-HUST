package vn.edu.hust.dmhust.modules.accommodation.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.accommodation.api.request.DecisionBody;
import vn.edu.hust.dmhust.modules.accommodation.api.response.StaffCancellationRequestResponse;
import vn.edu.hust.dmhust.modules.accommodation.application.authorization.StaffOperation;
import vn.edu.hust.dmhust.modules.accommodation.application.cancellationrequest.ManageAssignmentCancellationHandler;
import vn.edu.hust.dmhust.modules.accommodation.application.cancellationrequest.ReadStaffRequestHandler;
import vn.edu.hust.dmhust.modules.accommodation.domain.CancellationRequestStatus;
import vn.edu.hust.dmhust.platform.web.PageQuery;
import vn.edu.hust.dmhust.platform.web.PageResponse;
import vn.edu.hust.dmhust.platform.web.Sortable;

/** T-9 to T-11 of http-api.md: staff review of the cancellation requests in their buildings. */
@RestController
@RequestMapping("/api/cancellation-requests")
public class CancellationRequestController {

  private final ReadStaffRequestHandler reads;
  private final ManageAssignmentCancellationHandler cancellations;

  public CancellationRequestController(
      ReadStaffRequestHandler reads, ManageAssignmentCancellationHandler cancellations) {
    this.reads = reads;
    this.cancellations = cancellations;
  }

  @Operation(
      operationId = "listCancellationRequests",
      summary = "Cancellation requests in your buildings, oldest first")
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
      description = "submittedAt, then ,asc or ,desc; default submittedAt,asc",
      schema = @Schema(type = "string"))
  @ApiResponse(responseCode = "200", description = "A page of requests")
  @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED")
  @ApiResponse(responseCode = "401", description = "AUTH_REQUIRED")
  @ApiResponse(responseCode = "403", description = "FORBIDDEN")
  @StaffOperation(
      vn.edu.hust.dmhust.modules.identity.contract.Operation.ASSIGNMENT_CANCELLATION_DECIDE)
  @GetMapping
  public vn.edu.hust.dmhust.platform.web.ApiResponse<PageResponse<StaffCancellationRequestResponse>>
      list(
          @RequestParam(required = false) CancellationRequestStatus status,
          @Parameter(hidden = true) @Sortable("submittedAt") PageQuery page) {
    return vn.edu.hust.dmhust.platform.web.ApiResponse.ok(
        PageResponse.of(
            reads.list(status, page.pageable()), StaffCancellationRequestResponse::from));
  }

  @Operation(
      operationId = "approveCancellationRequest",
      summary = "Approve a pending request; its assignment is cancelled")
  @ApiResponse(responseCode = "200", description = "The request, APPROVED")
  @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED")
  @ApiResponse(responseCode = "401", description = "AUTH_REQUIRED")
  @ApiResponse(responseCode = "403", description = "FORBIDDEN or CSRF_INVALID")
  @ApiResponse(responseCode = "404", description = "NOT_FOUND")
  @ApiResponse(
      responseCode = "409",
      description =
          "CANCELLATION_REQUEST_STATE_CONFLICT, ASSIGNMENT_STATE_CONFLICT or CONCURRENT_RETRY")
  @StaffOperation(
      vn.edu.hust.dmhust.modules.identity.contract.Operation.ASSIGNMENT_CANCELLATION_DECIDE)
  @PostMapping("/{requestId}/approve")
  public vn.edu.hust.dmhust.platform.web.ApiResponse<StaffCancellationRequestResponse> approve(
      @PathVariable UUID requestId, @RequestBody(required = false) DecisionBody body) {
    return vn.edu.hust.dmhust.platform.web.ApiResponse.ok(
        StaffCancellationRequestResponse.from(
            cancellations.approve(requestId, body == null ? null : body.reason())));
  }

  @Operation(
      operationId = "rejectCancellationRequest",
      summary = "Reject a pending request; its assignment stays allocated")
  @ApiResponse(responseCode = "200", description = "The request, REJECTED")
  @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED")
  @ApiResponse(responseCode = "401", description = "AUTH_REQUIRED")
  @ApiResponse(responseCode = "403", description = "FORBIDDEN or CSRF_INVALID")
  @ApiResponse(responseCode = "404", description = "NOT_FOUND")
  @ApiResponse(
      responseCode = "409",
      description =
          "CANCELLATION_REQUEST_STATE_CONFLICT, ASSIGNMENT_STATE_CONFLICT or CONCURRENT_RETRY")
  @StaffOperation(
      vn.edu.hust.dmhust.modules.identity.contract.Operation.ASSIGNMENT_CANCELLATION_DECIDE)
  @PostMapping("/{requestId}/reject")
  public vn.edu.hust.dmhust.platform.web.ApiResponse<StaffCancellationRequestResponse> reject(
      @PathVariable UUID requestId, @RequestBody(required = false) DecisionBody body) {
    return vn.edu.hust.dmhust.platform.web.ApiResponse.ok(
        StaffCancellationRequestResponse.from(
            cancellations.reject(requestId, body == null ? null : body.reason())));
  }
}
