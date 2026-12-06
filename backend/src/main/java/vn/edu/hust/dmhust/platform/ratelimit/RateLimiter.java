package vn.edu.hust.dmhust.platform.ratelimit;

/**
 * The shared rate limiter (S2-PLAT-RL; contract C-06 of S2-F12): it decides and records attempts
 * per {@link RateLimitPolicy} and {@link RateLimitSubject}, in the caller's transaction, across
 * every application instance. The implementation is {@link PostgresRateLimiter}.
 */
public interface RateLimiter {

  /**
   * Decides an attempt and, when allowed, records it as consuming allowance, atomically and in the
   * caller's transaction (MANDATORY: outside one it throws {@code
   * IllegalTransactionStateException}). Acceptance is that transaction's commit; a rollback counts
   * nothing; a denied attempt records nothing. Unavailable limit state denies (fail closed).
   */
  RateLimitDecision acquire(RateLimitPolicy policy, RateLimitSubject subject);

  /**
   * Records an event that starts the cooldown without consuming allowance (AC-S2-F12-011-04), in
   * the caller's transaction (MANDATORY); a failure propagates.
   */
  void recordCooldown(RateLimitPolicy policy, RateLimitSubject subject);
}
