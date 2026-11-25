package vn.edu.hust.dmhust.modules.identity.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import vn.edu.hust.dmhust.modules.identity.application.error.IdentityErrorCode;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.support.MutableClock;

/**
 * Research B5: a fixed window per source address on the injectable clock; {@code X-Forwarded-For}
 * counts only behind a configured trusted proxy.
 */
class RegistrationRateLimiterTest {

  private final MutableClock clock = new MutableClock(Instant.parse("2026-11-21T08:00:00Z"));

  @Test
  @Tag("AC-S1-F02-010-11")
  void tenRegistrationsAnHourAreAllowedAndTheEleventhIsRateLimited() {
    RegistrationRateLimiter limiter = limiter("");
    for (int i = 0; i < 10; i++) {
      assertThatCode(() -> limiter.acquire(from("203.0.113.7"))).doesNotThrowAnyException();
    }
    clock.advance(Duration.ofMinutes(20));

    DomainException refused =
        catchThrowableOfType(DomainException.class, () -> limiter.acquire(from("203.0.113.7")));
    assertThat(refused.code()).isEqualTo(IdentityErrorCode.RATE_LIMITED.name());
    assertThat(refused.retryAfter()).isEqualTo(Duration.ofMinutes(40));
  }

  @Test
  @Tag("AC-S1-F02-010-11")
  void anotherAddressIsUnaffected() {
    RegistrationRateLimiter limiter = limiter("");
    exhaust(limiter, "203.0.113.7");
    assertThatCode(() -> limiter.acquire(from("198.51.100.9"))).doesNotThrowAnyException();
  }

  @Test
  @Tag("AC-S1-F02-010-11")
  void theWindowResetsAfterOneHour() {
    RegistrationRateLimiter limiter = limiter("");
    exhaust(limiter, "203.0.113.7");
    clock.advance(Duration.ofMinutes(59).plusSeconds(59));
    assertThat(refused(limiter, from("203.0.113.7"))).as("still inside the window").isTrue();

    clock.advance(Duration.ofSeconds(1));
    assertThat(refused(limiter, from("203.0.113.7"))).as("a new window").isFalse();
  }

  @Test
  @Tag("AC-S1-F02-010-11")
  void forwardedForIsIgnoredUnlessTheDirectPeerIsATrustedProxy() {
    RegistrationRateLimiter untrusted = limiter("");
    exhaust(untrusted, "10.0.0.5");
    MockHttpServletRequest spoofed = from("10.0.0.5");
    spoofed.addHeader("X-Forwarded-For", "192.0.2.44");
    assertThat(refused(untrusted, spoofed))
        .as("a client cannot escape the limit with its own header")
        .isTrue();

    RegistrationRateLimiter behindProxy = limiter("10.0.0.5, 10.0.0.6");
    exhaust(behindProxy, "10.0.0.5", "192.0.2.44");
    assertThat(refused(behindProxy, forwarded("10.0.0.5", "192.0.2.44"))).isTrue();
    assertThat(refused(behindProxy, forwarded("10.0.0.5", "192.0.2.45")))
        .as("the proxy's clients are counted apart")
        .isFalse();
    assertThat(refused(behindProxy, forwarded("10.0.0.5", "192.0.2.44, 10.0.0.6")))
        .as("trusted hops are skipped from the right")
        .isTrue();
    assertThat(refused(behindProxy, forwarded("10.0.0.5", "203.0.113.1, 192.0.2.44")))
        .as("a value the client prepended is not trusted")
        .isTrue();
  }

  @Test
  @Tag("AC-S1-F02-010-11")
  void trackedKeysStayBoundedUnderMoreThanTenThousandUniqueClients() {
    RegistrationRateLimiter limiter = limiter("");
    for (int i = 0; i < 12_000; i++) {
      limiter.acquire(from("198.51." + (i / 256) + "." + (i % 256)));
    }
    assertThat(limiter.trackedKeys()).isLessThanOrEqualTo(RegistrationRateLimiter.MAX_ENTRIES);
  }

  private RegistrationRateLimiter limiter(String trustedProxies) {
    return new RegistrationRateLimiter(10, Duration.ofHours(1), trustedProxies, clock);
  }

  private static void exhaust(RegistrationRateLimiter limiter, String remote) {
    for (int i = 0; i < 10; i++) {
      limiter.acquire(from(remote));
    }
  }

  private static void exhaust(RegistrationRateLimiter limiter, String proxy, String client) {
    for (int i = 0; i < 10; i++) {
      limiter.acquire(forwarded(proxy, client));
    }
  }

  private static boolean refused(RegistrationRateLimiter limiter, MockHttpServletRequest request) {
    try {
      limiter.acquire(request);
      return false;
    } catch (DomainException e) {
      return IdentityErrorCode.RATE_LIMITED.name().equals(e.code());
    }
  }

  private static MockHttpServletRequest from(String remote) {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/auth/register");
    request.setRemoteAddr(remote);
    return request;
  }

  private static MockHttpServletRequest forwarded(String proxy, String forwardedFor) {
    MockHttpServletRequest request = from(proxy);
    request.addHeader("X-Forwarded-For", forwardedFor);
    return request;
  }
}
