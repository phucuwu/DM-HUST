package vn.edu.hust.dmhust.modules.notification.support;

import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import vn.edu.hust.dmhust.modules.notification.application.notice.ManageNoticeHandler;
import vn.edu.hust.dmhust.modules.notification.domain.NoticeSource;
import vn.edu.hust.dmhust.modules.student.StudentApiIT;

/** Base of the S2-F17 integration tests: one shared context with the producer doubles. */
@Import(NotificationTestConfig.class)
public abstract class NotificationIT extends StudentApiIT {

  @Autowired protected ManageNoticeHandler notices;

  /** Polls both doubled sources until they are drained. */
  protected void pollAll() {
    for (NoticeSource source :
        new NoticeSource[] {NoticeSource.APPLICATION, NoticeSource.RESIDENCY}) {
      while (notices.poll(source, ManageNoticeHandler.BATCH) == ManageNoticeHandler.BATCH) {
        // keep reading
      }
    }
  }

  protected long noticesOf(UUID student) {
    return jdbc.queryForObject(
        "SELECT count(*) FROM notice WHERE recipient_account_id = ?", Long.class, student);
  }
}
