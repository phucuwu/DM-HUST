package vn.edu.hust.dmhust.platform.ratelimit;

import java.time.Instant;
import java.util.Objects;

/** The outcome of {@link RateLimiter#acquire}: allowed, or denied with the earliest retry. */
public sealed interface RateLimitDecision
    permits RateLimitDecision.Allowed, RateLimitDecision.Denied {

  /** The attempt is allowed and has been recorded in the caller's transaction. */
  record Allowed() implements RateLimitDecision {}

  /**
   * The attempt is denied and nothing was recorded.
   *
   * @param retryAt the earliest instant at which a retry can succeed, if nothing else happens
   * @param reason {@code LIMITED} by the policy, or {@code UNAVAILABLE} when the limit state could
   *     not be read or written (fail closed, P-04)
   */
  record Denied(Instant retryAt, Reason reason) implements RateLimitDecision {
    public Denied {
      Objects.requireNonNull(retryAt, "retryAt");
      Objects.requireNonNull(reason, "reason");
    }
  }

  /** Why an attempt is denied. A public response never tells the two apart. */
  enum Reason {
    LIMITED,
    UNAVAILABLE
  }

  default boolean allowed() {
    return this instanceof Allowed;
  }
}
