package vn.edu.hust.dmhust.modules.accommodation.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.accommodation.api.response.AllocationCandidatePageResponse;
import vn.edu.hust.dmhust.modules.accommodation.application.allocation.ReadAllocationCandidateHandler;
import vn.edu.hust.dmhust.modules.accommodation.application.authorization.StaffOperation;
import vn.edu.hust.dmhust.platform.web.PageQuery;

/** T-1 of http-api.md: the ranked queue evaluated for one room. */
@RestController
@RequestMapping("/api/allocation-candidates")
public class AllocationCandidateController {

  private final ReadAllocationCandidateHandler candidates;

  public AllocationCandidateController(ReadAllocationCandidateHandler candidates) {
    this.candidates = candidates;
  }

  @Operation(
      operationId = "listAllocationCandidates",
      summary = "The ranked queue, each candidate evaluated for one room; the order is fixed")
  @Parameter(
      name = "page",
      in = ParameterIn.QUERY,
      schema = @Schema(type = "integer", minimum = "0", defaultValue = "0"))
  @Parameter(
      name = "size",
      in = ParameterIn.QUERY,
      schema = @Schema(type = "integer", minimum = "1", maximum = "100", defaultValue = "20"))
  @ApiResponse(responseCode = "200", description = "One page of the queue; an unlocked snapshot")
  @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED")
  @ApiResponse(responseCode = "401", description = "AUTH_REQUIRED")
  @ApiResponse(responseCode = "403", description = "FORBIDDEN")
  @ApiResponse(responseCode = "404", description = "NOT_FOUND")
  @ApiResponse(
      responseCode = "409",
      description = "ROOM_NOT_ALLOCATABLE, ALLOCATION_HELD or CONCURRENT_RETRY")
  // TRACE: US-S2-F14-001 AC-S2-F14-001-02 AC-S2-F14-001-03
  @StaffOperation(vn.edu.hust.dmhust.modules.identity.contract.Operation.ROOM_ALLOCATE)
  @GetMapping
  public vn.edu.hust.dmhust.platform.web.ApiResponse<AllocationCandidatePageResponse> list(
      @RequestParam UUID roomId, @Parameter(hidden = true) PageQuery page) {
    return vn.edu.hust.dmhust.platform.web.ApiResponse.ok(
        AllocationCandidatePageResponse.from(
            candidates.candidates(roomId, page.page(), page.size())));
  }
}
