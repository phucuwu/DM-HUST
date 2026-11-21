package vn.edu.hust.dmhust.modules.identity.domain;

import java.time.Duration;

/**
 * Session lifetime rules (BR-AUTH-16, 17; research SD-04): a session expires after 30 minutes
 * without a meaningful request, exactly to the second; background requests and refreshes never
 * extend it; there is no absolute lifetime (GAP-AUTH-06).
 */
// TRACE: US-S1-F02-003 AC-S1-F02-003-01 AC-S1-F02-003-02
public final class SessionRules {

  public static final Duration IDLE_TIMEOUT = Duration.ofMinutes(30);

  private SessionRules() {}
}
