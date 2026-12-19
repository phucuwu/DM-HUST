package vn.edu.hust.dmhust.modules.notification.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.notification.api.response.NoticeInboxResponse;
import vn.edu.hust.dmhust.modules.notification.api.response.NoticeTargetResponse;
import vn.edu.hust.dmhust.modules.notification.application.notice.ManageNoticeHandler;
import vn.edu.hust.dmhust.modules.notification.application.notice.ReadNoticeHandler;
import vn.edu.hust.dmhust.platform.web.ApiResponse;
import vn.edu.hust.dmhust.platform.web.PageQuery;

/** The signed-in student's own notices (S2-F17 contract http-api §1). */
@RestController
@Tag(name = "notice-controller")
public class NoticeController {

  private final ReadNoticeHandler read;
  private final ManageNoticeHandler manage;

  public NoticeController(ReadNoticeHandler read, ManageNoticeHandler manage) {
    this.read = read;
    this.manage = manage;
  }

  /** Own notices, newest first, with the Unread count. */
  @Operation(operationId = "listOwnNotices", summary = "List own notices")
  @GetMapping("/api/me/notices")
  // TRACE: US-S2-F17-002 AC-S2-F17-002-01
  public ApiResponse<NoticeInboxResponse> list(PageQuery page) {
    return ApiResponse.ok(NoticeInboxResponse.from(read.inbox(page.page(), page.size())));
  }

  /** Marks an own notice Read; idempotent. Another account's notice answers 404. */
  @Operation(operationId = "markOwnNoticeRead", summary = "Mark an own notice read")
  @PostMapping("/api/me/notices/{noticeId}/read")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  // TRACE: US-S2-F17-002 AC-S2-F17-002-02 AC-S2-F17-002-03
  public void markRead(@PathVariable UUID noticeId) {
    manage.markRead(noticeId);
  }

  /** Marks an own notice Read and returns its link target only. */
  @Operation(operationId = "openOwnNotice", summary = "Open an own notice")
  @PostMapping("/api/me/notices/{noticeId}/open")
  // TRACE: US-S2-F17-002 AC-S2-F17-002-04
  public ApiResponse<NoticeTargetResponse> open(@PathVariable UUID noticeId) {
    return ApiResponse.ok(NoticeTargetResponse.from(manage.open(noticeId)));
  }
}
