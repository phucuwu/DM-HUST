package vn.edu.hust.dmhust.modules.notification.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** S2-F17 T108: at most three attempts, spaced 5 and 30 minutes (proposal P-04). */
class RetryScheduleTest {

  @Test
  @Tag("AC-S2-F17-005-01")
  void theSecondAttemptComesFiveMinutesAfterTheFirstFailure() {
    assertThat(RetrySchedule.after(1)).contains(Duration.ofMinutes(5));
  }

  @Test
  @Tag("AC-S2-F17-005-01")
  void theThirdAttemptComesThirtyMinutesAfterTheSecondFailure() {
    assertThat(RetrySchedule.after(2)).contains(Duration.ofMinutes(30));
  }

  @Test
  @Tag("AC-S2-F17-005-01")
  void thereIsNoFourthAttempt() {
    assertThat(RetrySchedule.after(3)).isEmpty();
    assertThat(RetrySchedule.after(4)).isEmpty();
    assertThat(RetrySchedule.MAX_ATTEMPTS).isEqualTo(3);
  }

  @Test
  void noFailureHasNoNextAttempt() {
    assertThatThrownBy(() -> RetrySchedule.after(0)).isInstanceOf(IllegalArgumentException.class);
  }
}
