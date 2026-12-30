package vn.edu.hust.dmhust.modules.notification.support;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.edu.hust.dmhust.modules.notification.domain.NoticeSource;

/**
 * Pins 2.08's stored position of one source at a real producer's current head for the length of a
 * test, then puts back what was there. The shared test database also serves the contexts whose
 * feeds are test doubles ({@link NotificationTestConfig}), which store their own positions in the
 * same row; pinning keeps the two from skipping each other's outcomes. Tests run one at a time.
 */
public final class FeedPositionPin implements AutoCloseable {

  private final JdbcTemplate jdbc;
  private final NoticeSource source;
  private final List<Long> before;

  private FeedPositionPin(JdbcTemplate jdbc, NoticeSource source, long head) {
    this.jdbc = jdbc;
    this.source = source;
    this.before =
        jdbc.queryForList(
            "SELECT last_position FROM notification_feed_position WHERE source = ?",
            Long.class,
            source.name());
    jdbc.update(
        "INSERT INTO notification_feed_position (source, last_position, updated_at)"
            + " VALUES (?, ?, now()) ON CONFLICT (source) DO UPDATE SET last_position = ?",
        source.name(),
        head,
        head);
  }

  /** Pins {@code source} at {@code head}: the next poll reads only outcomes committed after it. */
  public static FeedPositionPin at(JdbcTemplate jdbc, NoticeSource source, long head) {
    return new FeedPositionPin(jdbc, source, head);
  }

  /** 2.08's stored position of the pinned source. */
  public long position() {
    return jdbc.queryForObject(
        "SELECT last_position FROM notification_feed_position WHERE source = ?",
        Long.class,
        source.name());
  }

  /** Moves the stored position back to {@code position}, as after a crash before it was saved. */
  public void rewindTo(long position) {
    jdbc.update(
        "UPDATE notification_feed_position SET last_position = ? WHERE source = ?",
        position,
        source.name());
  }

  @Override
  public void close() {
    if (before.isEmpty()) {
      jdbc.update("DELETE FROM notification_feed_position WHERE source = ?", source.name());
    } else {
      rewindTo(before.getFirst());
    }
  }
}
