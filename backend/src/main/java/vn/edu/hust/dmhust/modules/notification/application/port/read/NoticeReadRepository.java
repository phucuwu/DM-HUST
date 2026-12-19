package vn.edu.hust.dmhust.modules.notification.application.port.read;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Reads of a recipient's notices; never another recipient's. */
public interface NoticeReadRepository {

  /** The recipient's notices, newest first, id as tie-breaker. */
  List<NoticeRow> inbox(UUID recipientAccountId, int page, int size);

  long count(UUID recipientAccountId);

  long unreadCount(UUID recipientAccountId);

  /** The notice when it is the recipient's; empty otherwise. */
  Optional<NoticeRow> find(UUID noticeId, UUID recipientAccountId);
}
