package vn.edu.hust.dmhust.modules.notification.application.notice;

import java.util.List;
import vn.edu.hust.dmhust.modules.notification.application.port.read.NoticeRow;

/** One page of a student's notices, with the Unread count. */
public record NoticeInbox(
    List<NoticeRow> items, int page, int size, long totalElements, long unreadCount) {

  public NoticeInbox {
    items = List.copyOf(items);
  }
}
