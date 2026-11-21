package vn.edu.hust.dmhust.modules.identity.domain;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * Password sign-in lockout (research B4; AC-S1-F02-011-04). Five consecutive failures lock sign-in
 * for 15 minutes, covering {@code [T, T+15 min)}. While locked, an attempt changes nothing. The
 * first failure after a lock has expired starts a new count. A success resets everything.
 *
 * <p>This is the reference model of the single conditional SQL statement the persistence layer
 * runs; that statement must give the same results under concurrency.
 */
// TRACE: US-S1-F02-011 AC-S1-F02-011-04
public final class LockoutPolicy {

  public static final int MAX_FAILURES = 5;
  public static final Duration LOCK_DURATION = Duration.ofMinutes(15);

  /** The two lockout columns of an account. */
  public record State(int failedCount, Instant lockedUntil) {
    public static final State CLEAN = new State(0, null);

    public State {
      if (failedCount < 0) {
        throw new IllegalArgumentException("failedCount must be >= 0");
      }
    }
  }

  private final Clock clock;

  public LockoutPolicy(Clock clock) {
    this.clock = Objects.requireNonNull(clock);
  }

  public boolean isLocked(State state) {
    return state.lockedUntil() != null && state.lockedUntil().isAfter(clock.instant());
  }

  /** The state after a wrong password; unchanged while locked. */
  public State afterFailure(State state) {
    Instant now = clock.instant();
    if (isLocked(state)) {
      return state;
    }
    // An expired lock is cleared by the first failure after it, which starts a new count. Keeping
    // the expired instant would make every later failure look like "first after expiry" again, and
    // the account could never be locked twice.
    boolean lockExpired = state.lockedUntil() != null;
    int count = lockExpired ? 1 : state.failedCount() + 1;
    Instant lockedUntil = count >= MAX_FAILURES ? now.plus(LOCK_DURATION) : null;
    return new State(count, lockedUntil);
  }

  /** The state after a correct password. */
  public State afterSuccess(State state) {
    return State.CLEAN;
  }
}
