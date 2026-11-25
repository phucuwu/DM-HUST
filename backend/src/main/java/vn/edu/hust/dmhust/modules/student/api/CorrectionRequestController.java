package vn.edu.hust.dmhust.modules.student.api;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.servlet.http.HttpServletRequest;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.student.application.authorization.RequireOperation;
import vn.edu.hust.dmhust.modules.student.application.authorization.RequireStudent;
import vn.edu.hust.dmhust.modules.student.application.correction.command.DecideCorrectionRequestHandler;
import vn.edu.hust.dmhust.modules.student.application.correction.command.SubmitCorrectionRequestHandler;
import vn.edu.hust.dmhust.modules.student.application.correction.query.ListCorrectionRequestsHandler;
import vn.edu.hust.dmhust.platform.web.ApiError;
import vn.edu.hust.dmhust.platform.web.ApiResponse;
import vn.edu.hust.dmhust.platform.web.InvalidRequestException;
import vn.edu.hust.dmhust.platform.web.PageQuery;
import vn.edu.hust.dmhust.platform.web.PageResponse;

/**
 * Correction requests (contracts/student-api.yaml): the student's own, which take no request or
 * student identifier (BR-AUTH-04), and the System Administrator's queue and decisions.
 */
@RestController
public class CorrectionRequestController {

  /** {@code CorrectionRequestInput}. */
  @Schema(
      name = "CorrectionRequestInput",
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public static final class CorrectionRequestInput {
    @JsonProperty
    @Schema(
        description = "Proposed values, by field name",
        requiredMode = Schema.RequiredMode.REQUIRED)
    private Map<String, Object> changes;

    @JsonProperty
    @Schema(minLength = 1, maxLength = 500, requiredMode = Schema.RequiredMode.REQUIRED)
    private String reason;
  }

  /** The body of {@code rejectCorrectionRequest}. */
  @Schema(
      name = "CorrectionRejection",
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public static final class CorrectionRejection {
    @JsonProperty
    @Schema(minLength = 1, maxLength = 500, requiredMode = Schema.RequiredMode.REQUIRED)
    private String reason;
  }

  private final SubmitCorrectionRequestHandler submit;
  private final ListCorrectionRequestsHandler list;
  private final DecideCorrectionRequestHandler decide;

  public CorrectionRequestController(
      SubmitCorrectionRequestHandler submit,
      ListCorrectionRequestsHandler list,
      DecideCorrectionRequestHandler decide) {
    this.submit = submit;
    this.list = list;
    this.decide = decide;
  }

  /** Operation {@code submitCorrectionRequest}. */
  @Operation(operationId = "submitCorrectionRequest")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "201",
      description = "Stored as OPEN; the profile is unchanged")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "400",
      description = "VALIDATION_FAILED")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "403",
      description = "FORBIDDEN (not a Student) or PROFILE_NOT_APPROVED")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "409",
      description = "CORRECTION_REQUEST_ALREADY_OPEN")
  @RequireStudent
  @PostMapping("/api/me/student-profile/correction-requests")
  // TRACE: US-S1-F03-008 AC-S1-F03-008-01 AC-S1-F03-008-02 AC-S1-F03-008-03
  public ResponseEntity<ApiResponse<CorrectionRequestView>> submit(
      @RequestBody CorrectionRequestInput input) {
    Map<String, Object> changes =
        input.changes == null ? new LinkedHashMap<>() : new LinkedHashMap<>(input.changes);
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(ApiResponse.ok(CorrectionRequestView.from(submit.submit(changes, input.reason))));
  }

  /** Operation {@code listOwnCorrectionRequests}. */
  @Operation(operationId = "listOwnCorrectionRequests")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Own requests only, newest first")
  @RequireStudent
  @GetMapping("/api/me/student-profile/correction-requests")
  // TRACE: US-S1-F03-008 AC-S1-F03-008-09 BR-AUTH-04
  public ApiResponse<PageResponse<CorrectionRequestView>> own(
      @Parameter(hidden = true) HttpServletRequest request, PageQuery page) {
    OnlyParameters.allow(request, Set.of("page", "size"));
    return ApiResponse.ok(
        PageResponse.of(list.own(page.page(), page.size()).map(CorrectionRequestView::from)));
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
  @GetMapping("/api/admin/correction-requests")
  // TRACE: US-S1-F03-008 AC-S1-F03-008-05
  public ApiResponse<PageResponse<CorrectionRequestView>> open(
      @RequestParam(name = "status", required = false) String status, PageQuery page) {
    if (!"OPEN".equals(status)) {
      throw new InvalidRequestException(
          List.of(new ApiError.FieldError("status", "NOT_ALLOWED", "Must be OPEN.")));
    }
    return ApiResponse.ok(
        PageResponse.of(list.open(page.page(), page.size()).map(CorrectionRequestView::from)));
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
  @PostMapping("/api/admin/correction-requests/{requestId}/approve")
  // TRACE: US-S1-F03-008 AC-S1-F03-008-06 AC-S1-F03-008-07 AC-S1-F03-008-10
  public ApiResponse<CorrectionRequestView> approve(@PathVariable UUID requestId) {
    return ApiResponse.ok(CorrectionRequestView.from(decide.approve(requestId)));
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
  @PostMapping("/api/admin/correction-requests/{requestId}/reject")
  // TRACE: US-S1-F03-008 AC-S1-F03-008-08 AC-S1-F03-008-10
  public ApiResponse<CorrectionRequestView> reject(
      @PathVariable UUID requestId, @RequestBody CorrectionRejection body) {
    return ApiResponse.ok(CorrectionRequestView.from(decide.reject(requestId, body.reason)));
  }
}
