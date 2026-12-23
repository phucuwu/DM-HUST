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

  /**
   * Inserts the notices that do not exist yet for their source event and recipient.
   *
   * @return the ids of the notices inserted; a notice that already existed is not listed
   */
  List<UUID> createIfAbsent(List<Notice> notices);

  /**
   * Creates the email delivery of each notice that has none yet (S2-F17 T112): {@code SUPPRESSED}
   * when the recipient has switched business emails off, else {@code PENDING} with no attempt, due
   * at {@code now}. An Inactive account or a missing address is decided at send time.
   *
   * @return the number of deliveries created
   */
  int createDeliveries(List<UUID> noticeIds, Instant now);

  void advancePosition(NoticeSource source, long position, Instant now);

  /**
   * Sets Read when the notice is the recipient's and still Unread.
   *
   * @return whether the notice is the recipient's
   */
  boolean markRead(UUID noticeId, UUID recipientAccountId, Instant now);

  /**
   * Deletes up to {@code batch} of the oldest notices created before {@code cutoff}; their delivery
   * rows go with them (ON DELETE CASCADE).
   *
   * @return the number of notices deleted
   */
  int purgeCreatedBefore(Instant cutoff, int batch);
}
