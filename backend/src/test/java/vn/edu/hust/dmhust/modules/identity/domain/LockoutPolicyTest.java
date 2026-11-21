package vn.edu.hust.dmhust.modules.identity.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Research B4: five consecutive failures lock password sign-in for 15 minutes, covering {@code [T,
 * T+15 min)}. Time comes from an injected clock.
 */
class LockoutPolicyTest {

  private static final Instant T = Instant.parse("2026-11-21T08:00:00Z");

  private static LockoutPolicy at(Instant now) {
    return new LockoutPolicy(Clock.fixed(now, ZoneOffset.UTC));
  }

  private static LockoutPolicy.State failTimes(LockoutPolicy.State state, int times, Instant now) {
    for (int i = 0; i < times; i++) {
      state = at(now).afterFailure(state);
    }
    return state;
  }

  @Test
  @Tag("AC-S1-F02-011-04")
  void theFifthConsecutiveFailureLocksForFifteenMinutes() {
    LockoutPolicy.State four = failTimes(LockoutPolicy.State.CLEAN, 4, T.minusSeconds(60));
    assertThat(four.failedCount()).isEqualTo(4);
    assertThat(four.lockedUntil()).isNull();

    LockoutPolicy.State fifth = at(T).afterFailure(four);
    assertThat(fifth.failedCount()).isEqualTo(5);
    assertThat(fifth.lockedUntil()).isEqualTo(T.plus(Duration.ofMinutes(15)));
  }

  @Test
  @Tag("AC-S1-F02-011-04")
  void theLockCoversExactlyFifteenMinutes() {
    LockoutPolicy.State locked = failTimes(LockoutPolicy.State.CLEAN, 5, T);
    assertThat(at(T).isLocked(locked)).isTrue();
    assertThat(at(T.plusSeconds(14 * 60 + 59)).isLocked(locked)).isTrue();
    assertThat(at(T.plusSeconds(15 * 60)).isLocked(locked)).isFalse();
    assertThat(at(T.plusSeconds(15 * 60 + 1)).isLocked(locked)).isFalse();
  }

  @Test
  @Tag("AC-S1-F02-011-04")
  void aSuccessResetsTheCount() {
    LockoutPolicy.State three = failTimes(LockoutPolicy.State.CLEAN, 3, T);
    LockoutPolicy.State reset = at(T).afterSuccess(three);
    assertThat(reset.failedCount()).isZero();
    assertThat(reset.lockedUntil()).isNull();
    // The next four failures do not lock: the count started again.
    assertThat(at(T).isLocked(failTimes(reset, 4, T))).isFalse();
  }

  @Test
  @Tag("AC-S1-F02-011-04")
  void anAttemptWhileLockedChangesNothing() {
    LockoutPolicy.State locked = failTimes(LockoutPolicy.State.CLEAN, 5, T);
    LockoutPolicy.State later = at(T.plusSeconds(600)).afterFailure(locked);
    assertThat(later).isEqualTo(locked);
  }

  @Test
  @Tag("AC-S1-F02-011-04")
  void afterTheLockExpiresTheCountStartsAgain() {
    LockoutPolicy.State locked = failTimes(LockoutPolicy.State.CLEAN, 5, T);
    Instant expired = T.plus(Duration.ofMinutes(15));

    LockoutPolicy.State one = at(expired).afterFailure(locked);
    assertThat(one.failedCount()).isEqualTo(1);
    assertThat(at(expired).isLocked(one)).isFalse();

    LockoutPolicy.State four = failTimes(one, 3, expired);
    assertThat(at(expired).isLocked(four)).isFalse();
    LockoutPolicy.State relocked = at(expired).afterFailure(four);
    assertThat(relocked.lockedUntil()).isEqualTo(expired.plus(Duration.ofMinutes(15)));
  }
}
