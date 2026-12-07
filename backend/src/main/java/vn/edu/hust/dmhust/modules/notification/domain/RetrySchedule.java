package vn.edu.hust.dmhust.modules.notification.domain;

import java.time.Duration;
import java.util.Optional;

/**
 * When a failed delivery is attempted again: at most three attempts in total, the second 5 minutes
 * after the first failure and the third 30 minutes after the second (AC-S2-F17-005-01, proposal
 * P-04).
 */
public final class RetrySchedule {

  /** The most attempts the delivery job makes; a staff retry may add one each time. */
  public static final int MAX_ATTEMPTS = 3;

  private RetrySchedule() {}

  /** The wait before the next attempt after {@code failedAttempts} failures; empty when none. */
  // TRACE: US-S2-F17-005 AC-S2-F17-005-01
  public static Optional<Duration> after(int failedAttempts) {
    return switch (failedAttempts) {
      case 1 -> Optional.of(Duration.ofMinutes(5));
      case 2 -> Optional.of(Duration.ofMinutes(30));
      default -> Optional.empty();
    };
  }
}
