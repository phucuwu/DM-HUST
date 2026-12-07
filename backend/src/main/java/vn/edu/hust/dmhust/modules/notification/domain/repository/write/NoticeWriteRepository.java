package vn.edu.hust.dmhust.modules.notification.domain.repository.write;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.notification.domain.Notice;
import vn.edu.hust.dmhust.modules.notification.domain.NoticeSource;

/** Writes of notices and feed positions; participates in the caller's transaction. */
public interface NoticeWriteRepository {

  /**
   * Locks the source's position row ({@code FOR UPDATE}), creating it at 0 when missing, and
   * returns the last processed position.
   */
  long lockPosition(NoticeSource source, Instant now);

  /** Inserts the notices that do not exist yet for their source event and recipient. */
  int createIfAbsent(List<Notice> notices);

  void advancePosition(NoticeSource source, long position, Instant now);

  /**
   * Sets Read when the notice is the recipient's and still Unread.
   *
   * @return whether the notice is the recipient's
   */
  boolean markRead(UUID noticeId, UUID recipientAccountId, Instant now);

  /**
   * Deletes at most {@code batch} notices created before {@code cutoff}, oldest first, with their
   * delivery rows (cascade). Touches no other table.
   *
   * @return the number deleted
   */
  int purgeCreatedBefore(Instant cutoff, int batch);
}
