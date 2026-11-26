package vn.edu.hust.dmhust.modules.student.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.student.api.request.CorrectionRejectionRequest;
import vn.edu.hust.dmhust.modules.student.api.response.CorrectionRequestResponse;
import vn.edu.hust.dmhust.modules.student.application.authorization.RequireOperation;
import vn.edu.hust.dmhust.modules.student.application.correctionrequest.ManageCorrectionRequestHandler;
import vn.edu.hust.dmhust.modules.student.application.correctionrequest.ReadCorrectionRequestHandler;
import vn.edu.hust.dmhust.platform.web.ApiError;
import vn.edu.hust.dmhust.platform.web.ApiResponse;
import vn.edu.hust.dmhust.platform.web.InvalidRequestException;
import vn.edu.hust.dmhust.platform.web.PageQuery;
import vn.edu.hust.dmhust.platform.web.PageResponse;

/** The System Administrator's correction request queue and decisions. */
@RestController
@RequestMapping("/api/admin/correction-requests")
@Tag(name = "correction-request-controller")
public class CorrectionRequestController {

  private final ReadCorrectionRequestHandler read;
  private final ManageCorrectionRequestHandler manage;

  public CorrectionRequestController(
      ReadCorrectionRequestHandler read, ManageCorrectionRequestHandler manage) {
    this.read = read;
    this.manage = manage;
  }

  /** Operation {@code listCorrectionRequests}: {@code status=OPEN} only. */
  @Operation(operationId = "listCorrectionRequests")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "OPEN requests, oldest first")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "403",
      description = "FORBIDDEN (any role but System Administrator)")
  @RequireOperation(vn.edu.hust.dmhust.modules.identity.contract.Operation.CORRECTION_REQUEST_LIST)
  @GetMapping
  // TRACE: US-S1-F03-008 AC-S1-F03-008-05
  public ApiResponse<PageResponse<CorrectionRequestResponse>> open(
      @RequestParam(name = "status", required = false) String status, PageQuery page) {
    if (!"OPEN".equals(status)) {
      throw new InvalidRequestException(
          List.of(new ApiError.FieldError("status", "NOT_ALLOWED", "Must be OPEN.")));
    }
    return ApiResponse.ok(
        PageResponse.of(read.open(page.page(), page.size()).map(CorrectionRequestResponse::from)));
  }

  /** Operation {@code approveCorrectionRequest}. */
  @Operation(operationId = "approveCorrectionRequest")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "APPROVED and applied")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "403",
      description = "FORBIDDEN")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "404",
      description = "NOT_FOUND")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "409",
      description = "CORRECTION_REQUEST_STATE_CONFLICT, or a correction failure (nothing applied)")
  @RequireOperation(
      vn.edu.hust.dmhust.modules.identity.contract.Operation.CORRECTION_REQUEST_DECIDE)
  @PostMapping("/{requestId}/approve")
  // TRACE: US-S1-F03-008 AC-S1-F03-008-06 AC-S1-F03-008-07 AC-S1-F03-008-10
  public ApiResponse<CorrectionRequestResponse> approve(@PathVariable UUID requestId) {
    return ApiResponse.ok(CorrectionRequestResponse.from(manage.approve(requestId)));
  }

  /** Operation {@code rejectCorrectionRequest}. */
  @Operation(operationId = "rejectCorrectionRequest")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "REJECTED")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "400",
      description = "VALIDATION_FAILED (missing reason)")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "403",
      description = "FORBIDDEN")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "404",
      description = "NOT_FOUND")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "409",
      description = "CORRECTION_REQUEST_STATE_CONFLICT")
  @RequireOperation(
      vn.edu.hust.dmhust.modules.identity.contract.Operation.CORRECTION_REQUEST_DECIDE)
  @PostMapping("/{requestId}/reject")
  // TRACE: US-S1-F03-008 AC-S1-F03-008-08 AC-S1-F03-008-10
  public ApiResponse<CorrectionRequestResponse> reject(
      @PathVariable UUID requestId, @RequestBody CorrectionRejectionRequest body) {
    return ApiResponse.ok(CorrectionRequestResponse.from(manage.reject(requestId, body.reason())));
  }
}
