package vn.edu.hust.dmhust.modules.accommodation.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.accommodation.api.request.AllocateRoomBody;
import vn.edu.hust.dmhust.modules.accommodation.api.request.CancelAssignmentBody;
import vn.edu.hust.dmhust.modules.accommodation.api.request.CheckInBody;
import vn.edu.hust.dmhust.modules.accommodation.api.request.CheckoutBody;
import vn.edu.hust.dmhust.modules.accommodation.api.request.TransferBody;
import vn.edu.hust.dmhust.modules.accommodation.api.response.CheckInResponse;
import vn.edu.hust.dmhust.modules.accommodation.api.response.CheckoutResponse;
import vn.edu.hust.dmhust.modules.accommodation.api.response.RoomAssignmentDetailResponse;
import vn.edu.hust.dmhust.modules.accommodation.api.response.RoomAssignmentResponse;
import vn.edu.hust.dmhust.modules.accommodation.api.response.TransferResponse;
import vn.edu.hust.dmhust.modules.accommodation.application.allocation.ManageRoomAssignmentHandler;
import vn.edu.hust.dmhust.modules.accommodation.application.authorization.StaffOperation;
import vn.edu.hust.dmhust.modules.accommodation.application.cancellationrequest.ManageAssignmentCancellationHandler;
import vn.edu.hust.dmhust.modules.accommodation.application.residency.ManageResidencyHandler;
import vn.edu.hust.dmhust.modules.accommodation.application.roomassignment.ReadStaffAssignmentHandler;
import vn.edu.hust.dmhust.modules.accommodation.domain.AssignmentStatus;
import vn.edu.hust.dmhust.platform.web.PageQuery;
import vn.edu.hust.dmhust.platform.web.PageResponse;
import vn.edu.hust.dmhust.platform.web.Sortable;

/** T-2 to T-8 of http-api.md: staff reads and commands on room assignments. */
@RestController
@RequestMapping("/api/room-assignments")
public class RoomAssignmentController {

  private final ManageRoomAssignmentHandler assignments;
  private final ReadStaffAssignmentHandler reads;
  private final ManageResidencyHandler residency;
  private final ManageAssignmentCancellationHandler cancellations;

  public RoomAssignmentController(
      ManageRoomAssignmentHandler assignments,
      ReadStaffAssignmentHandler reads,
      ManageResidencyHandler residency,
      ManageAssignmentCancellationHandler cancellations) {
    this.assignments = assignments;
    this.reads = reads;
    this.residency = residency;
    this.cancellations = cancellations;
  }

  @Operation(
      operationId = "listRoomAssignments",
      summary = "Room assignments in your buildings; default sort startDate,desc")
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
  @ApiResponse(responseCode = "200", description = "A page of assignments")
  @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED")
  @ApiResponse(responseCode = "401", description = "AUTH_REQUIRED")
  @ApiResponse(responseCode = "403", description = "FORBIDDEN")
  @StaffOperation(vn.edu.hust.dmhust.modules.identity.contract.Operation.ASSIGNMENT_READ)
  @GetMapping
  public vn.edu.hust.dmhust.platform.web.ApiResponse<PageResponse<RoomAssignmentResponse>> list(
      @RequestParam(required = false) UUID roomId,
      @RequestParam(required = false) UUID buildingId,
      @RequestParam(required = false) AssignmentStatus status,
      @RequestParam(required = false) UUID studentAccountId,
      @Parameter(hidden = true) @Sortable({"startDate", "createdAt"}) PageQuery page) {
    return vn.edu.hust.dmhust.platform.web.ApiResponse.ok(
        PageResponse.of(
            reads.list(roomId, buildingId, status, studentAccountId, page.pageable()),
            RoomAssignmentResponse::from));
  }

  @Operation(
      operationId = "readRoomAssignment",
      summary = "One room assignment with its residency history and requests")
  @ApiResponse(responseCode = "200", description = "The assignment")
  @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED")
  @ApiResponse(responseCode = "401", description = "AUTH_REQUIRED")
  @ApiResponse(responseCode = "403", description = "FORBIDDEN")
  @ApiResponse(responseCode = "404", description = "NOT_FOUND")
  @StaffOperation(vn.edu.hust.dmhust.modules.identity.contract.Operation.ASSIGNMENT_READ)
  @GetMapping("/{assignmentId}")
  public vn.edu.hust.dmhust.platform.web.ApiResponse<RoomAssignmentDetailResponse> read(
      @PathVariable UUID assignmentId) {
    return vn.edu.hust.dmhust.platform.web.ApiResponse.ok(
        RoomAssignmentDetailResponse.from(reads.read(assignmentId)));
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

  @Operation(
      operationId = "recordCheckIn",
      summary = "Record an arrival, or the start of a continuing resident's next stay")
  @ApiResponse(responseCode = "200", description = "The assignment, CHECKED_IN")
  @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED")
  @ApiResponse(responseCode = "401", description = "AUTH_REQUIRED")
  @ApiResponse(responseCode = "403", description = "FORBIDDEN or CSRF_INVALID")
  @ApiResponse(responseCode = "404", description = "NOT_FOUND")
  @ApiResponse(
      responseCode = "409",
      description =
          "CHECK_IN_PENDING_CANCELLATION, CHECK_IN_TIME_CONFLICT, ARRIVAL_OUTSIDE_RESERVATION,"
              + " ROOM_UNAVAILABLE_FOR_ARRIVAL, OVERSTAY_CONFLICT, STUDENT_ASSIGNMENT_OVERLAP,"
              + " ASSIGNMENT_STATE_CONFLICT, EFFECTIVE_TIME_IN_FUTURE, EFFECTIVE_TIME_OUT_OF_ORDER"
              + " or CONCURRENT_RETRY")
  @StaffOperation(vn.edu.hust.dmhust.modules.identity.contract.Operation.CHECK_IN_RECORD)
  @PostMapping("/{assignmentId}/check-in")
  public vn.edu.hust.dmhust.platform.web.ApiResponse<CheckInResponse> checkIn(
      @PathVariable UUID assignmentId, @RequestBody(required = false) CheckInBody body) {
    return vn.edu.hust.dmhust.platform.web.ApiResponse.ok(
        CheckInResponse.from(
            residency.checkIn(assignmentId, body == null ? null : body.effectiveAt())));
  }

  @Operation(
      operationId = "recordTransfer",
      summary = "Move a resident to another room at one instant")
  @ApiResponse(
      responseCode = "201",
      description = "The assignment the move ended and the one it created")
  @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED")
  @ApiResponse(responseCode = "401", description = "AUTH_REQUIRED")
  @ApiResponse(responseCode = "403", description = "FORBIDDEN or CSRF_INVALID")
  @ApiResponse(responseCode = "404", description = "NOT_FOUND")
  @ApiResponse(
      responseCode = "409",
      description =
          "ASSIGNMENT_STATE_CONFLICT, TRANSFER_TARGET_INVALID, ROOM_NOT_ALLOCATABLE,"
              + " ROOM_CAPACITY_EXCEEDED, STUDENT_ASSIGNMENT_OVERLAP, REVISED_END_INVALID,"
              + " EFFECTIVE_TIME_IN_FUTURE, EFFECTIVE_TIME_OUT_OF_ORDER or CONCURRENT_RETRY")
  @StaffOperation(vn.edu.hust.dmhust.modules.identity.contract.Operation.ROOM_TRANSFER)
  @PostMapping("/{assignmentId}/transfer")
  @ResponseStatus(HttpStatus.CREATED)
  public vn.edu.hust.dmhust.platform.web.ApiResponse<TransferResponse> transfer(
      @PathVariable UUID assignmentId, @RequestBody(required = false) TransferBody body) {
    TransferBody valid = TransferBody.required(body);
    return vn.edu.hust.dmhust.platform.web.ApiResponse.ok(
        TransferResponse.from(
            residency.transfer(
                assignmentId,
                valid.targetRoomId(),
                valid.effectiveAt(),
                valid.reason(),
                valid.revisedExpectedEndDate())));
  }

  @Operation(
      operationId = "recordCheckout",
      summary = "Record a departure; its clearance stays pending")
  @ApiResponse(responseCode = "200", description = "The assignment, CHECKED_OUT, and its clearance")
  @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED")
  @ApiResponse(responseCode = "401", description = "AUTH_REQUIRED")
  @ApiResponse(responseCode = "403", description = "FORBIDDEN or CSRF_INVALID")
  @ApiResponse(responseCode = "404", description = "NOT_FOUND")
  @ApiResponse(
      responseCode = "409",
      description =
          "ASSIGNMENT_STATE_CONFLICT, CHECKOUT_REASON_REQUIRED, EFFECTIVE_TIME_IN_FUTURE,"
              + " EFFECTIVE_TIME_OUT_OF_ORDER or CONCURRENT_RETRY")
  @StaffOperation(vn.edu.hust.dmhust.modules.identity.contract.Operation.CHECK_OUT_RECORD)
  @PostMapping("/{assignmentId}/checkout")
  public vn.edu.hust.dmhust.platform.web.ApiResponse<CheckoutResponse> checkOut(
      @PathVariable UUID assignmentId, @RequestBody(required = false) CheckoutBody body) {
    CheckoutBody given = body == null ? new CheckoutBody(null, null) : body;
    return vn.edu.hust.dmhust.platform.web.ApiResponse.ok(
        CheckoutResponse.from(
            residency.checkOut(assignmentId, given.effectiveAt(), given.reason())));
  }

  @Operation(
      operationId = "cancelRoomAssignment",
      summary = "Cancel an assignment before arrival, with a reason")
  @ApiResponse(responseCode = "200", description = "The assignment, CANCELLED")
  @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED")
  @ApiResponse(responseCode = "401", description = "AUTH_REQUIRED")
  @ApiResponse(responseCode = "403", description = "FORBIDDEN or CSRF_INVALID")
  @ApiResponse(responseCode = "404", description = "NOT_FOUND")
  @ApiResponse(
      responseCode = "409",
      description =
          "ASSIGNMENT_STATE_CONFLICT, CANCELLATION_REQUEST_PENDING, EFFECTIVE_TIME_IN_FUTURE,"
              + " EFFECTIVE_TIME_OUT_OF_ORDER or CONCURRENT_RETRY")
  @StaffOperation(vn.edu.hust.dmhust.modules.identity.contract.Operation.ASSIGNMENT_CANCEL)
  @PostMapping("/{assignmentId}/cancel")
  public vn.edu.hust.dmhust.platform.web.ApiResponse<RoomAssignmentResponse> cancel(
      @PathVariable UUID assignmentId, @RequestBody(required = false) CancelAssignmentBody body) {
    CancelAssignmentBody given = body == null ? new CancelAssignmentBody(null, null) : body;
    return vn.edu.hust.dmhust.platform.web.ApiResponse.ok(
        RoomAssignmentResponse.from(
            cancellations.cancel(assignmentId, given.reason(), given.effectiveAt())));
  }
}
