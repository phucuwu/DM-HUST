package vn.edu.hust.dmhust.modules.notification.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** S2-F17 T108: three attempts at 0, 5 and 30 minutes (P-04). */
class RetryScheduleTest {

  @Test
  @Tag("AC-S2-F17-005-01")
  void theSecondAttemptComesAfterFiveMinutesTheThirdAfterThirtyThenNone() {
    assertThat(RetrySchedule.after(1)).contains(Duration.ofMinutes(5));
    assertThat(RetrySchedule.after(2)).contains(Duration.ofMinutes(30));
    assertThat(RetrySchedule.after(3)).isEmpty();
    assertThat(RetrySchedule.after(4)).isEmpty();
    assertThat(RetrySchedule.MAX_ATTEMPTS).isEqualTo(3);
  }
}
