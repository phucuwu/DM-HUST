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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.accommodation.api.request.ReviewNoteBody;
import vn.edu.hust.dmhust.modules.accommodation.api.response.ClearanceReviewItemResponse;
import vn.edu.hust.dmhust.modules.accommodation.api.response.StayClearanceResponse;
import vn.edu.hust.dmhust.modules.accommodation.application.authorization.StaffOperation;
import vn.edu.hust.dmhust.modules.accommodation.application.clearance.ManageClearanceReviewItemHandler;
import vn.edu.hust.dmhust.modules.accommodation.application.clearance.ReadClearanceHandler;
import vn.edu.hust.dmhust.modules.accommodation.domain.Clearance;
import vn.edu.hust.dmhust.platform.web.PageQuery;
import vn.edu.hust.dmhust.platform.web.PageResponse;
import vn.edu.hust.dmhust.platform.web.Sortable;

/**
 * T-17 to T-19 of http-api.md: the clearances of departed students and the finance changes to
 * review. No endpoint finalizes or holds a clearance ([DEC3] BA-8).
 */
@RestController
public class ClearanceController {

  private final ReadClearanceHandler reads;
  private final ManageClearanceReviewItemHandler items;

  public ClearanceController(ReadClearanceHandler reads, ManageClearanceReviewItemHandler items) {
    this.reads = reads;
    this.items = items;
  }

  @Operation(
      operationId = "listClearances",
      summary = "Financial clearances of the stays that ended in your buildings")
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
      description = "openedAt, then ,asc or ,desc; default openedAt,asc",
      schema = @Schema(type = "string"))
  @ApiResponse(responseCode = "200", description = "A page of clearances")
  @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED")
  @ApiResponse(responseCode = "401", description = "AUTH_REQUIRED")
  @ApiResponse(responseCode = "403", description = "FORBIDDEN")
  @StaffOperation(vn.edu.hust.dmhust.modules.identity.contract.Operation.CLEARANCE_READ)
  @GetMapping("/api/clearances")
  public vn.edu.hust.dmhust.platform.web.ApiResponse<PageResponse<StayClearanceResponse>> list(
      @RequestParam(required = false) Clearance.Status status,
      @Parameter(hidden = true) @Sortable("openedAt") PageQuery page) {
    return vn.edu.hust.dmhust.platform.web.ApiResponse.ok(
        PageResponse.of(reads.list(status, page.pageable()), StayClearanceResponse::from));
  }

  @Operation(operationId = "readClearance", summary = "One financial clearance")
  @ApiResponse(responseCode = "200", description = "The clearance")
  @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED")
  @ApiResponse(responseCode = "401", description = "AUTH_REQUIRED")
  @ApiResponse(responseCode = "403", description = "FORBIDDEN")
  @ApiResponse(responseCode = "404", description = "NOT_FOUND")
  @StaffOperation(vn.edu.hust.dmhust.modules.identity.contract.Operation.CLEARANCE_READ)
  @GetMapping("/api/clearances/{clearanceId}")
  public vn.edu.hust.dmhust.platform.web.ApiResponse<StayClearanceResponse> read(
      @PathVariable UUID clearanceId) {
    return vn.edu.hust.dmhust.platform.web.ApiResponse.ok(
        StayClearanceResponse.from(reads.read(clearanceId)));
  }

  @Operation(
      operationId = "listClearanceReviewItems",
      summary = "Open review items: finance changes after a clearance became final")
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
      description = "raisedAt, then ,asc or ,desc; default raisedAt,asc",
      schema = @Schema(type = "string"))
  @ApiResponse(responseCode = "200", description = "A page of open review items")
  @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED")
  @ApiResponse(responseCode = "401", description = "AUTH_REQUIRED")
  @ApiResponse(responseCode = "403", description = "FORBIDDEN")
  @StaffOperation(vn.edu.hust.dmhust.modules.identity.contract.Operation.CLEARANCE_READ)
  @GetMapping("/api/clearance-review-items")
  public vn.edu.hust.dmhust.platform.web.ApiResponse<PageResponse<ClearanceReviewItemResponse>>
      openItems(@Parameter(hidden = true) @Sortable("raisedAt") PageQuery page) {
    return vn.edu.hust.dmhust.platform.web.ApiResponse.ok(
        PageResponse.of(reads.openItems(page.pageable()), ClearanceReviewItemResponse::from));
  }

  @Operation(
      operationId = "resolveClearanceReviewItem",
      summary = "Mark a review item as reviewed; the clearance stays final")
  @ApiResponse(responseCode = "200", description = "The review item, resolved")
  @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED")
  @ApiResponse(responseCode = "401", description = "AUTH_REQUIRED")
  @ApiResponse(responseCode = "403", description = "FORBIDDEN or CSRF_INVALID")
  @ApiResponse(responseCode = "404", description = "NOT_FOUND")
  @ApiResponse(
      responseCode = "409",
      description = "CLEARANCE_REVIEW_ITEM_RESOLVED or CONCURRENT_RETRY")
  @StaffOperation(vn.edu.hust.dmhust.modules.identity.contract.Operation.CLEARANCE_REVIEW_RESOLVE)
  @PostMapping("/api/clearance-review-items/{reviewItemId}/resolve")
  public vn.edu.hust.dmhust.platform.web.ApiResponse<ClearanceReviewItemResponse> resolve(
      @PathVariable UUID reviewItemId, @RequestBody(required = false) ReviewNoteBody body) {
    return vn.edu.hust.dmhust.platform.web.ApiResponse.ok(
        ClearanceReviewItemResponse.from(
            items.resolve(reviewItemId, body == null ? null : body.note())));
  }
}
