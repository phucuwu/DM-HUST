package vn.edu.hust.dmhust.modules.notification.domain;

import java.time.Duration;
import java.util.Optional;

/**
 * When a failed delivery is attempted again: at most three attempts in total (AC-S2-F17-005-01),
 * the second 5 minutes after the first failure and the third 30 minutes after the second (proposal
 * P-04).
 */
// TRACE: US-S2-F17-005 AC-S2-F17-005-01
public final class RetrySchedule {

  /** The most attempts the scheduler makes; a staff retry adds one more. */
  public static final int MAX_ATTEMPTS = 3;

  private static final Duration AFTER_FIRST = Duration.ofMinutes(5);
  private static final Duration AFTER_SECOND = Duration.ofMinutes(30);

  private RetrySchedule() {}

  /**
   * The wait before the next attempt, given the number of attempts that have failed.
   *
   * @return empty once {@link #MAX_ATTEMPTS} attempts have failed
   */
  // TRACE: US-S2-F17-005 AC-S2-F17-005-01
  public static Optional<Duration> after(int failedAttempts) {
    if (failedAttempts < 1) {
      throw new IllegalArgumentException("failedAttempts must be at least 1");
    }
    return switch (failedAttempts) {
      case 1 -> Optional.of(AFTER_FIRST);
      case 2 -> Optional.of(AFTER_SECOND);
      default -> Optional.empty();
    };
  }
}
