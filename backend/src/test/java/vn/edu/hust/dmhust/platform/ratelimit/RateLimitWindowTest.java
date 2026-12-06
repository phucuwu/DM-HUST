package vn.edu.hust.dmhust.platform.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.platform.ratelimit.RateLimitWindow.Event;

/** S2-F12 T033: the pure decision rule of the rate limiter, at its exact boundaries. */
class RateLimitWindowTest {

  /** The replacement policy of the account BSP: 30 s apart, at most five a day. */
  private static final RateLimitPolicy REPLACEMENT =
      new RateLimitPolicy("test.replacement", Duration.ofSeconds(30), 5, Duration.ofHours(24));

  private static final Instant T0 = Instant.parse("2026-12-06T08:00:00Z");

  @Test
  @Tag("AC-S2-F12-011-02")
  void theCooldownEndsExactlyThirtySecondsAfterTheLastEvent() {
    List<Event> events = List.of(new Event(T0, true));

    assertThat(RateLimitWindow.retryAt(REPLACEMENT, events, T0.plusMillis(29_999)))
        .contains(T0.plusSeconds(30));
    assertThat(RateLimitWindow.retryAt(REPLACEMENT, events, T0.plusSeconds(30))).isEmpty();
  }

  @Test
  @Tag("AC-S2-F12-011-02")
  void anEventExactlyOneWindowOldNoLongerCounts() {
    List<Event> five = fiveAcceptedThirtySecondsApart();
    Instant sixth = T0.plus(Duration.ofMinutes(10));

    assertThat(RateLimitWindow.retryAt(REPLACEMENT, five, sixth))
        .contains(T0.plus(Duration.ofHours(24)));
    assertThat(RateLimitWindow.retryAt(REPLACEMENT, five, T0.plus(Duration.ofHours(24)))).isEmpty();
    assertThat(
            RateLimitWindow.retryAt(
                REPLACEMENT, five, T0.plus(Duration.ofHours(24)).minusNanos(1_000)))
        .contains(T0.plus(Duration.ofHours(24)));
  }

  @Test
  @Tag("AC-S2-F12-011-02")
  void crossingMidnightChangesNothing() {
    ZoneId vietnam = ZoneId.of("Asia/Ho_Chi_Minh");
    Instant beforeMidnight = LocalDateTime.parse("2026-12-06T23:59:50").atZone(vietnam).toInstant();
    List<Event> events = List.of(new Event(beforeMidnight, true));

    assertThat(RateLimitWindow.retryAt(REPLACEMENT, events, beforeMidnight.plusSeconds(29)))
        .contains(beforeMidnight.plusSeconds(30));
    assertThat(RateLimitWindow.retryAt(REPLACEMENT, events, beforeMidnight.plusSeconds(30)))
        .isEmpty();
  }

  @Test
  @Tag("AC-S2-F12-011-04")
  void aCooldownOnlyEventStartsTheCooldownWithoutConsumingAllowance() {
    List<Event> events = new ArrayList<>(fiveAcceptedThirtySecondsApart().subList(0, 4));
    Instant initialEmail = T0.plus(Duration.ofMinutes(5));
    events.add(new Event(initialEmail, false));

    assertThat(RateLimitWindow.retryAt(REPLACEMENT, events, initialEmail.plusSeconds(10)))
        .contains(initialEmail.plusSeconds(30));
    assertThat(RateLimitWindow.retryAt(REPLACEMENT, events, initialEmail.plusSeconds(30)))
        .as("four consuming events leave one allowance")
        .isEmpty();
  }

  @Test
  @Tag("AC-S2-F12-011-02")
  void aDenialGivesTheLaterOfTheCooldownAndTheCapEnd() {
    List<Event> five = fiveAcceptedThirtySecondsApart();
    Instant lastPlusTen = T0.plusSeconds(4 * 30 + 10);

    assertThat(RateLimitWindow.retryAt(REPLACEMENT, five, lastPlusTen))
        .contains(T0.plus(Duration.ofHours(24)));
    assertThat(RateLimitWindow.retryAt(REPLACEMENT, List.of(), T0)).isEmpty();
  }

  @Test
  void aPolicyRefusesInvalidSettings() {
    assertThatThrownBy(
            () -> new RateLimitPolicy("Bad Name", Duration.ZERO, 1, Duration.ofMinutes(1)))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(
            () -> new RateLimitPolicy("x".repeat(41), Duration.ZERO, 1, Duration.ofMinutes(1)))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(
            () -> new RateLimitPolicy("p", Duration.ofSeconds(-1), 1, Duration.ofMinutes(1)))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new RateLimitPolicy("p", Duration.ZERO, 0, Duration.ofMinutes(1)))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new RateLimitPolicy("p", Duration.ZERO, 1, Duration.ZERO))
        .isInstanceOf(IllegalArgumentException.class);
  }

  private static List<Event> fiveAcceptedThirtySecondsApart() {
    List<Event> events = new ArrayList<>();
    for (int i = 0; i < 5; i++) {
      events.add(new Event(T0.plusSeconds(30L * i), true));
    }
    return events;
  }
}
