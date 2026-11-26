package vn.edu.hust.dmhust.modules.identity.infrastructure.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Optional;
import java.util.Set;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import vn.edu.hust.dmhust.modules.identity.application.session.ManageSessionHandler;
import vn.edu.hust.dmhust.modules.identity.application.session.ReadSessionHandler;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;

/**
 * Authenticates a request from its {@code access_token} cookie (research SD-03, SD-04): the token
 * must be a valid DMS token, and its session must pass {@link ManageSessionHandler} or {@link
 * ReadSessionHandler}. A request marked {@code X-Background-Request: true} or targeting {@code
 * /api/auth/refresh}, {@code /api/auth/login}, or {@code /api/auth/register} is checked without
 * extending the session.
 *
 * <p>A missing or invalid credential leaves the request anonymous, so that sign-in and registration
 * still work with a stale cookie; the authorization rules then answer 401 {@code AUTH_REQUIRED} on
 * protected routes. No HTTP session is created.
 */
// TRACE: US-S1-F02-003 AC-S1-F02-003-01 AC-S1-F02-003-02 AC-S1-F02-003-09
public final class SessionAuthenticationFilter extends OncePerRequestFilter {

  static final String BACKGROUND_HEADER = "X-Background-Request";
  static final Set<String> NO_TOUCH_PATHS =
      Set.of("/api/auth/refresh", "/api/auth/login", "/api/auth/register");

  private final DmsJwtCodec codec;
  private final ManageSessionHandler manageSessions;
  private final ReadSessionHandler readSessions;

  public SessionAuthenticationFilter(
      DmsJwtCodec codec, ManageSessionHandler manageSessions, ReadSessionHandler readSessions) {
    this.codec = codec;
    this.manageSessions = manageSessions;
    this.readSessions = readSessions;
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    String token = accessToken(request);
    if (token != null) {
      try {
        DmsJwtCodec.AccessToken access = codec.decode(token);
        // The access cookie (Path=/api) also reaches public auth endpoints; refresh, login and
        // register are not user session activity (BQ-02), so they are checked without touching.
        boolean background =
            "true".equalsIgnoreCase(request.getHeader(BACKGROUND_HEADER))
                || NO_TOUCH_PATHS.contains(path(request));
        Optional<CurrentAccount> authenticated =
            background
                ? readSessions.authenticate(access.accountId(), access.sessionId())
                : manageSessions.authenticate(access.accountId(), access.sessionId());
        authenticated.ifPresent(account -> {
          SecurityContext context = SecurityContextHolder.createEmptyContext();
          context.setAuthentication(new DmsAuthentication(account));
          SecurityContextHolder.setContext(context);
        });
      } catch (DmsJwtCodec.InvalidTokenException ignored) {
        // Anonymous: protected routes answer 401.
      }
    }
    chain.doFilter(request, response);
  }

  private static String path(HttpServletRequest request) {
    String path = request.getRequestURI().substring(request.getContextPath().length());
    return path.endsWith("/") && path.length() > 1 ? path.substring(0, path.length() - 1) : path;
  }

  private static String accessToken(HttpServletRequest request) {
    Cookie[] cookies = request.getCookies();
    if (cookies == null) {
      return null;
    }
    for (Cookie cookie : cookies) {
      if (AuthCookies.ACCESS.equals(cookie.getName()) && !cookie.getValue().isBlank()) {
        return cookie.getValue();
      }
    }
    return null;
  }
}
