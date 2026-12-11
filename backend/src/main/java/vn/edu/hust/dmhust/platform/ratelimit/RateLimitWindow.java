package vn.edu.hust.dmhust.platform.ratelimit;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * The pure decision of a {@link RateLimitPolicy} over the stored events of one key (S2-F12 research
 * R-07). An attempt is allowed when {@code now} is at or after the last event plus the cooldown,
 * and fewer than {@code cap} consuming events have {@code occurredAt > now - window}: an event
 * exactly one window old no longer counts (AC-S2-F12-011-02).
 */
final class RateLimitWindow {

  /** A stored event of the key. */
  record Event(Instant occurredAt, boolean consumesAllowance) {}

  private RateLimitWindow() {}

  /**
   * Empty when allowed; otherwise the earliest instant at which a retry can succeed: the later of
   * the cooldown end and, when the cap is reached, the time the oldest counted event leaves the
   * window.
   */
  static Optional<Instant> retryAt(RateLimitPolicy policy, List<Event> events, Instant now) {
    Instant cooldownEnd = null;
    Instant windowStart = now.minus(policy.window());
    List<Instant> counted = new ArrayList<>();
    for (Event event : events) {
      Instant end = event.occurredAt().plus(policy.cooldown());
      if (cooldownEnd == null || end.isAfter(cooldownEnd)) {
        cooldownEnd = end;
      }
      if (event.consumesAllowance() && event.occurredAt().isAfter(windowStart)) {
        counted.add(event.occurredAt());
      }
    }
    Instant retry = null;
    if (cooldownEnd != null && now.isBefore(cooldownEnd)) {
      retry = cooldownEnd;
    }
    if (counted.size() >= policy.cap()) {
      counted.sort(Comparator.naturalOrder());
      Instant capEnd = counted.get(counted.size() - policy.cap()).plus(policy.window());
      if (retry == null || capEnd.isAfter(retry)) {
        retry = capEnd;
      }
    }
    return Optional.ofNullable(retry);
  }
}
