package vn.edu.hust.dmhust.modules.identity.infrastructure.security;

import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import vn.edu.hust.dmhust.modules.identity.api.port.RegistrationThrottle;
import vn.edu.hust.dmhust.modules.identity.application.error.IdentityErrorCode;
import vn.edu.hust.dmhust.platform.error.DomainException;

/**
 * The registration limit per source address (research B5; DEC BQ-35): a fixed window in memory, on
 * the injectable clock, bounded by an O(1) LRU cache so memory stays capped under >10,000 unique
 * client keys. Every registration attempt counts, whatever its outcome, so the limit also slows
 * probing for emails in use.
 *
 * <p>The source is the direct peer. {@code X-Forwarded-For} is read only when the peer is one of
 * {@code DMS_TRUSTED_PROXIES} (exact addresses); the client is then the right-most address that is
 * not a trusted proxy, because everything to its left was written by the client.
 *
 * <p>Known limit: counters reset on restart and are not shared between instances (single instance
 * in Sprint 1, BQ-14).
 */
// TRACE: US-S1-F02-010 AC-S1-F02-010-11
public final class RegistrationRateLimiter implements RegistrationThrottle {

  static final String FORWARDED_FOR = "X-Forwarded-For";
  static final int MAX_ENTRIES = 10_000;

  private record Window(Instant start, int count) {}

  private final int limit;
  private final Duration window;
  private final Set<String> trustedProxies;
  private final Clock clock;
  private final Map<String, Window> windows =
      new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Window> eldest) {
          return size() > MAX_ENTRIES;
        }
      };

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
   * @throws DomainException {@code RATE_LIMITED}, with the time left in the window, when the source
   *     has used up its limit
   */
  @Override
  public void acquire(HttpServletRequest request) {
    String source = clientAddress(request);
    Instant now = clock.instant();
    Window refused = null;
    synchronized (windows) {
      Window current = windows.get(source);
      if (current == null || !now.isBefore(current.start().plus(window))) {
        windows.put(source, new Window(now, 1));
      } else if (current.count() >= limit) {
        refused = current;
      } else {
        windows.put(source, new Window(current.start(), current.count() + 1));
      }
    }
    if (refused != null) {
      throw IdentityErrorCode.rateLimited(Duration.between(now, refused.start().plus(window)));
    }
  }

  int trackedKeys() {
    synchronized (windows) {
      return windows.size();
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
