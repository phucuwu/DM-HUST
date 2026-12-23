package vn.edu.hust.dmhust.modules.notification.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.notification.api.response.NoticeFailureResponse;
import vn.edu.hust.dmhust.modules.notification.api.response.NoticeFailureRetryResponse;
import vn.edu.hust.dmhust.modules.notification.application.failure.ManageNoticeFailureHandler;
import vn.edu.hust.dmhust.modules.notification.application.failure.ReadNoticeFailureHandler;
import vn.edu.hust.dmhust.platform.web.ApiResponse;
import vn.edu.hust.dmhust.platform.web.PageQuery;
import vn.edu.hust.dmhust.platform.web.PageResponse;

/** The owning teams' failure queues of email deliveries (S2-F17 US-005; http-api §4). */
@RestController
@Tag(name = "notice-failure-controller")
public class NoticeFailureController {

  private final ReadNoticeFailureHandler read;
  private final ManageNoticeFailureHandler manage;

  public NoticeFailureController(ReadNoticeFailureHandler read, ManageNoticeFailureHandler manage) {
    this.read = read;
    this.manage = manage;
  }

  /** The team's failed deliveries within the caller's scope, newest failure first. */
  @Operation(operationId = "listNoticeFailures", summary = "List a team's failed notice emails")
  @GetMapping("/api/notice-failures")
  // TRACE: US-S2-F17-005 AC-S2-F17-005-02 AC-S2-F17-005-03
  public ApiResponse<PageResponse<NoticeFailureResponse>> list(
      @RequestParam(required = false) String team, PageQuery page) {
    return ApiResponse.ok(
        PageResponse.of(
            read.failures(team, page.page(), page.size()), NoticeFailureResponse::from));
  }

  /** One more attempt of the same delivery; 404 when it is outside the caller's queues. */
  @Operation(operationId = "retryNoticeFailure", summary = "Retry a failed notice email")
  @PostMapping("/api/notice-failures/{deliveryId}/retry")
  // TRACE: US-S2-F17-005 AC-S2-F17-005-04
  public ApiResponse<NoticeFailureRetryResponse> retry(@PathVariable UUID deliveryId) {
    return ApiResponse.ok(
        new NoticeFailureRetryResponse(deliveryId, manage.retry(deliveryId).name()));
  }
}
