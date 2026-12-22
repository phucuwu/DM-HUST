package vn.edu.hust.dmhust.modules.application.api;

import io.swagger.v3.oas.annotations.Operation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.application.api.response.QueueEntryResponse;
import vn.edu.hust.dmhust.modules.application.application.allocationqueue.ReadAllocationQueueHandler;
import vn.edu.hust.dmhust.platform.web.ApiResponse;
import vn.edu.hust.dmhust.platform.web.PageQuery;
import vn.edu.hust.dmhust.platform.web.PageResponse;

/**
 * The shared ranked queue for staff (http-api.md, staff). Read only: the order is fixed, so the
 * endpoint takes no {@code sort} and no route changes a position (006-04).
 */
@RestController
@RequestMapping("/api/allocation-queue")
public class AllocationQueueController {

  private final ReadAllocationQueueHandler queue;

  public AllocationQueueController(ReadAllocationQueueHandler queue) {
    this.queue = queue;
  }

  // TRACE: US-S2-F13-006 AC-S2-F13-006-01 AC-S2-F13-006-04
  @Operation(operationId = "listAllocationQueue", summary = "List the ranked allocation queue")
  @GetMapping
  public ApiResponse<PageResponse<QueueEntryResponse>> queue(PageQuery page) {
    return ApiResponse.ok(PageResponse.of(queue.page(page.pageable()), QueueEntryResponse::from));
  }
}
