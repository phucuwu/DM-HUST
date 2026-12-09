package vn.edu.hust.dmhust.modules.identity.application.recovery;

import java.time.Duration;
import vn.edu.hust.dmhust.platform.ratelimit.RateLimitPolicy;

/**
 * The limits of the account-recovery flows, approved by the lead in 09-approval-record-s2-f12.md
 * L-4 (BSP §5.17; AC-S2-F12-004-03, 004-04, 004-06, 005-02).
 */
public final class RecoveryPolicies {

  /**
   * Temporary-password replacement: 30 s apart, five accepted per rolling 24 hours, per account.
   */
  public static final RateLimitPolicy REPLACEMENT =
      new RateLimitPolicy("identity.replacement", Duration.ofSeconds(30), 5, Duration.ofHours(24));

  /** Forgot password: the same numbers, counted separately (AC-S2-F12-005-02). */
  public static final RateLimitPolicy PASSWORD_RESET =
      new RateLimitPolicy(
          "identity.password-reset", Duration.ofSeconds(30), 5, Duration.ofHours(24));

  /** Every public recovery request or completion: 20 per 15 minutes per source address. */
  public static final RateLimitPolicy ADDRESS =
      new RateLimitPolicy("identity.recovery-address", Duration.ZERO, 20, Duration.ofMinutes(15));

  private RecoveryPolicies() {}
}
