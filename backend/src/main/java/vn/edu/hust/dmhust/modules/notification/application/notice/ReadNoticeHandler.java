package vn.edu.hust.dmhust.modules.notification.application.notice;

import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.modules.notification.application.port.read.NoticeReadRepository;

/** The student's own inbox (AC-S2-F17-002-01). */
@Service
@Transactional(readOnly = true)
public class ReadNoticeHandler {

  private final NoticeReadRepository notices;
  private final StudentCaller caller;

  public ReadNoticeHandler(NoticeReadRepository notices, StudentCaller caller) {
    this.notices = notices;
    this.caller = caller;
  }

  // TRACE: US-S2-F17-002 AC-S2-F17-002-01 AC-S2-F17-002-03
  public NoticeInbox inbox(int page, int size) {
    UUID me = caller.require();
    return new NoticeInbox(
        notices.inbox(me, page, size), page, size, notices.count(me), notices.unreadCount(me));
  }
}
