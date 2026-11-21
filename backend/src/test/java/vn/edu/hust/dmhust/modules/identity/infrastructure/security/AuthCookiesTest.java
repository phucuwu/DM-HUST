package vn.edu.hust.dmhust.modules.identity.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseCookie;

/** SD-05: the two credential cookies and their attributes. */
class AuthCookiesTest {

  @Test
  void theAccessCookieIsHttpOnlyLaxAndScopedToTheApi() {
    ResponseCookie cookie = new AuthCookies(true, "").access("token-value");

    assertThat(cookie.getName()).isEqualTo("access_token");
    assertThat(cookie.getValue()).isEqualTo("token-value");
    assertThat(cookie.isHttpOnly()).isTrue();
    assertThat(cookie.isSecure()).isTrue();
    assertThat(cookie.getSameSite()).isEqualTo("Lax");
    assertThat(cookie.getPath()).isEqualTo("/api");
    assertThat(cookie.getDomain()).as("host-only").isNull();
    assertThat(cookie.getMaxAge()).isEqualTo(Duration.ofMinutes(10));
  }

  @Test
  void theRefreshCookieIsHttpOnlyStrictAndSentOnlyToTheRefreshRoute() {
    ResponseCookie cookie = new AuthCookies(true, "").refresh("opaque");

    assertThat(cookie.getName()).isEqualTo("refresh_token");
    assertThat(cookie.isHttpOnly()).isTrue();
    assertThat(cookie.isSecure()).isTrue();
    assertThat(cookie.getSameSite()).isEqualTo("Strict");
    assertThat(cookie.getPath()).isEqualTo("/api/auth/refresh");
    assertThat(cookie.getMaxAge().isNegative()).as("a session cookie: no Max-Age").isTrue();
  }

  @Test
  void secureAndDomainFollowTheSettings() {
    AuthCookies local = new AuthCookies(false, "");
    assertThat(local.access("t").isSecure()).isFalse();
    assertThat(local.refresh("r").isSecure()).isFalse();

    AuthCookies shared = new AuthCookies(true, "example.edu.vn");
    assertThat(shared.access("t").getDomain()).isEqualTo("example.edu.vn");
    assertThat(shared.refresh("r").getDomain()).isEqualTo("example.edu.vn");
  }

  @Test
  void expiredCookiesClearBothCredentialsWithTheSameScope() {
    AuthCookies cookies = new AuthCookies(true, "example.edu.vn");
    for (ResponseCookie expired :
        new ResponseCookie[] {cookies.expiredAccess(), cookies.expiredRefresh()}) {
      assertThat(expired.getValue()).isEmpty();
      assertThat(expired.getMaxAge()).isEqualTo(Duration.ZERO);
      assertThat(expired.isHttpOnly()).isTrue();
      assertThat(expired.getDomain()).isEqualTo("example.edu.vn");
    }
    assertThat(cookies.expiredAccess().getPath()).isEqualTo("/api");
    assertThat(cookies.expiredRefresh().getPath()).isEqualTo("/api/auth/refresh");
  }
}
