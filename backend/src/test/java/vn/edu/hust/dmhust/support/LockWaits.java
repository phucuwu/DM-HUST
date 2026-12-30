package vn.edu.hust.dmhust.support;

import java.time.Duration;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Detects a transaction that waits for a row lock, so a test that holds a lock on purpose can
 * release it at once instead of sleeping. Connections may run with {@code lock_timeout=5000}
 * ({@code DMS_DB_PG_OPTIONS}, Sprint 2 decision L-12), so a hold must end well within 5 s.
 */
public final class LockWaits {

  /**
   * How long a test waits for the waiter to appear. The bound covers the time the waiting session
   * needs to reach its lock, which grows under a loaded full check (S3-F20 DEF-02); it does not
   * lengthen any lock wait: the test releases the lock as soon as the waiter is seen, well inside
   * {@code lock_timeout}.
   */
  public static final Duration MAX_WAIT = Duration.ofSeconds(30);

  private LockWaits() {}

  /**
   * Returns once at least {@code count} sessions of this database wait for a lock.
   *
   * @throws AssertionError when that does not happen within {@link #MAX_WAIT}
   */
  public static void awaitWaiters(JdbcTemplate jdbc, int count) {
    long deadline = System.nanoTime() + MAX_WAIT.toNanos();
    while (true) {
      Integer waiting =
          jdbc.queryForObject(
              "SELECT count(*) FROM pg_stat_activity"
                  + " WHERE datname = current_database() AND wait_event_type = 'Lock'",
              Integer.class);
      if (waiting != null && waiting >= count) {
        return;
      }
      if (System.nanoTime() > deadline) {
        throw new AssertionError(
            "expected " + count + " session(s) waiting for a lock within " + MAX_WAIT);
      }
      try {
        Thread.sleep(10);
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        throw new AssertionError("interrupted while waiting for a lock waiter", e);
      }
    }
  }
}
