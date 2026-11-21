package vn.edu.hust.dmhust.modules.identity.infrastructure.security;

import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.stream.Collectors;
import vn.edu.hust.dmhust.modules.identity.infrastructure.web.IdentityException;

/**
 * The registration limit per source address (research B5; DEC BQ-35): a fixed window in memory, on
 * the injectable clock. Every registration attempt counts, whatever its outcome, so the limit also
 * slows probing for emails in use.
 *
 * <p>The source is the direct peer. {@code X-Forwarded-For} is read only when the peer is one of
 * {@code DMS_TRUSTED_PROXIES} (exact addresses); the client is then the right-most address that is
 * not a trusted proxy, because everything to its left was written by the client.
 *
 * <p>Known limit: counters reset on restart and are not shared between instances (single instance
 * in Sprint 1, BQ-14).
 */
// TRACE: US-S1-F02-010 AC-S1-F02-010-11
public final class RegistrationRateLimiter {

  static final String FORWARDED_FOR = "X-Forwarded-For";

  /** Beyond this many tracked addresses, expired windows are dropped before a new one is added. */
  private static final int PRUNE_THRESHOLD = 10_000;

  private record Window(Instant start, int count) {}

  private final int limit;
  private final Duration window;
  private final Set<String> trustedProxies;
  private final Clock clock;
  private final ConcurrentMap<String, Window> windows = new ConcurrentHashMap<>();

  public RegistrationRateLimiter(int limit, Duration window, String trustedProxies, Clock clock) {
    if (limit < 1) {
      throw new IllegalStateException("DMS_REGISTRATION_RATE_LIMIT must be at least 1");
    }
    if (window == null || window.isNegative() || window.isZero()) {
      throw new IllegalStateException("DMS_REGISTRATION_RATE_WINDOW must be a positive duration");
    }
    this.limit = limit;
    this.window = window;
    this.trustedProxies =
        trustedProxies == null
            ? Set.of()
            : Arrays.stream(trustedProxies.split(","))
                .map(String::strip)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
    this.clock = clock;
  }

  /**
   * Counts one registration attempt from the request's source.
   *
   * @throws IdentityException {@code RATE_LIMITED}, with the time left in the window, when the
   *     source has used up its limit
   */
  public void acquire(HttpServletRequest request) {
    String source = clientAddress(request);
    Instant now = clock.instant();
    if (windows.size() > PRUNE_THRESHOLD) {
      windows.values().removeIf(w -> !now.isBefore(w.start().plus(window)));
    }
    Window[] refused = new Window[1];
    windows.compute(
        source,
        (key, current) -> {
          if (current == null || !now.isBefore(current.start().plus(window))) {
            return new Window(now, 1);
          }
          if (current.count() >= limit) {
            refused[0] = current;
            return current;
          }
          return new Window(current.start(), current.count() + 1);
        });
    if (refused[0] != null) {
      throw IdentityException.rateLimited(Duration.between(now, refused[0].start().plus(window)));
    }
  }

  String clientAddress(HttpServletRequest request) {
    String peer = request.getRemoteAddr();
    if (!trustedProxies.contains(peer)) {
      return peer;
    }
    String forwarded = request.getHeader(FORWARDED_FOR);
    if (forwarded == null || forwarded.isBlank()) {
      return peer;
    }
    String[] hops = forwarded.split(",");
    for (int i = hops.length - 1; i >= 0; i--) {
      String hop = hops[i].strip();
      if (!hop.isEmpty() && !trustedProxies.contains(hop)) {
        return hop;
      }
    }
    return peer;
  }
}
