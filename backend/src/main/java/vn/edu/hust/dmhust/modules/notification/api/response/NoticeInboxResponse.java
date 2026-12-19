package vn.edu.hust.dmhust.modules.notification.api.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import vn.edu.hust.dmhust.modules.notification.application.notice.NoticeInbox;

/** One page of the caller's notices, newest first, with the Unread count. */
@Schema(name = "NoticeInbox")
public record NoticeInboxResponse(
    List<NoticeResponse> items,
    int page,
    int size,
    long totalElements,
    int totalPages,
    long unreadCount) {

  public NoticeInboxResponse {
    items = List.copyOf(items);
  }

  public static NoticeInboxResponse from(NoticeInbox inbox) {
    int pages = (int) ((inbox.totalElements() + inbox.size() - 1) / inbox.size());
    return new NoticeInboxResponse(
        inbox.items().stream().map(NoticeResponse::from).toList(),
        inbox.page(),
        inbox.size(),
        inbox.totalElements(),
        pages,
        inbox.unreadCount());
  }
}
