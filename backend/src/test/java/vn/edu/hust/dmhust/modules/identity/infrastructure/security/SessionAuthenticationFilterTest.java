package vn.edu.hust.dmhust.modules.identity.infrastructure.security;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import jakarta.servlet.FilterChain;
import jakarta.servlet.http.Cookie;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import vn.edu.hust.dmhust.modules.identity.application.session.ManageSessionHandler;
import vn.edu.hust.dmhust.modules.identity.application.session.ReadSessionHandler;
import vn.edu.hust.dmhust.support.TestKeys;

class SessionAuthenticationFilterTest {

  private final DmsJwtCodec codec =
      new DmsJwtCodec(
          TestKeys.JWT_SIGNING_KEY,
          "",
          Clock.fixed(Instant.parse("2026-11-25T00:00:00Z"), ZoneOffset.UTC));

  @AfterEach
  void clearContext() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void skipsTouchOnRefreshLoginAndRegisterWithOrWithoutTrailingSlash() throws Exception {
    for (String uri :
        new String[] {
          "/api/auth/refresh",
          "/api/auth/refresh/",
          "/api/auth/login",
          "/api/auth/login/",
          "/api/auth/register",
          "/api/auth/register/"
        }) {
      assertBackgroundFlag(uri, true);
    }
    assertBackgroundFlag("/api/me", false);
    assertBackgroundFlag("/api/me/", false);
  }

  private void assertBackgroundFlag(String uri, boolean expectedBackground) throws Exception {
    ManageSessionHandler manage = mock(ManageSessionHandler.class);
    ReadSessionHandler read = mock(ReadSessionHandler.class);
    UUID accountId = UUID.randomUUID();
    UUID sessionId = UUID.randomUUID();
    when(manage.authenticate(accountId, sessionId)).thenReturn(Optional.empty());
    when(read.authenticate(accountId, sessionId)).thenReturn(Optional.empty());

    SessionAuthenticationFilter filter = new SessionAuthenticationFilter(codec, manage, read);
    MockHttpServletRequest request = new MockHttpServletRequest("POST", uri);
    request.setCookies(new Cookie(AuthCookies.ACCESS, codec.encode(accountId, sessionId)));

    filter.doFilter(request, new MockHttpServletResponse(), mock(FilterChain.class));
    if (expectedBackground) {
      verify(read).authenticate(accountId, sessionId);
    } else {
      verify(manage).authenticate(accountId, sessionId);
    }
  }
}
