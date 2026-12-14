package vn.edu.hust.dmhust.modules.identity.infrastructure.security;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;
import vn.edu.hust.dmhust.modules.identity.api.port.AuthCookieDelivery;

/**
 * The two credential cookies of SD-05. JavaScript never reads either one ({@code HttpOnly}); the
 * browser stores nothing else.
 *
 * <ul>
 *   <li>{@code access_token}: {@code SameSite=Lax}, {@code Path=/api}, lives as long as the token
 *       (10 minutes);
 *   <li>{@code refresh_token}: {@code SameSite=Strict}, sent only to {@code /api/auth/refresh}; a
 *       session cookie, because the refresh token is valid only while its DMS session is.
 * </ul>
 *
 * {@code Secure} follows {@code DMS_COOKIE_SECURE} ({@code false} only in {@code local}); {@code
 * Domain} is set only when {@code DMS_COOKIE_DOMAIN} is, otherwise the cookies are host-only.
 */
// TRACE: US-S1-F02-003 AC-S1-F02-003-07
@Component
public class AuthCookies {

  public static final String ACCESS = "access_token";
  public static final String REFRESH = AuthCookieDelivery.REFRESH_COOKIE;
  static final String ACCESS_PATH = "/api";
  static final String REFRESH_PATH = "/api/auth/refresh";
  private final boolean secure;
  private final String domain;

  public AuthCookies(
      @Value("${dms.cookie.secure:true}") boolean secure,
      @Value("${dms.cookie.domain:}") String domain) {
    this.secure = secure;
    this.domain = domain == null || domain.isBlank() ? null : domain.strip();
  }

  public ResponseCookie access(String token) {
    return base(ACCESS, token, ACCESS_PATH, "Lax").maxAge(DmsJwtCodec.LIFETIME).build();
  }

  public ResponseCookie refresh(String token) {
    return base(REFRESH, token, REFRESH_PATH, "Strict").build();
  }

  public ResponseCookie expiredAccess() {
    return base(ACCESS, "", ACCESS_PATH, "Lax").maxAge(Duration.ZERO).build();
  }

  public ResponseCookie expiredRefresh() {
    return base(REFRESH, "", REFRESH_PATH, "Strict").maxAge(Duration.ZERO).build();
  }

  static final String GOOGLE_PATH = "/api/auth/google";
  static final Duration GOOGLE_BINDING_LIFETIME = Duration.ofMinutes(10);

  /**
   * The Google binding cookie (S2-F12 slice S10). {@code SameSite=Lax}, because Google's redirect
   * back is a top-level cross-site GET; the path limits it to the callback.
   */
  public ResponseCookie googleBinding(String value) {
    return base(AuthCookieDelivery.GOOGLE_BINDING_COOKIE, value, GOOGLE_PATH, "Lax")
        .maxAge(GOOGLE_BINDING_LIFETIME)
        .build();
  }

  public ResponseCookie expiredGoogleBinding() {
    return base(AuthCookieDelivery.GOOGLE_BINDING_COOKIE, "", GOOGLE_PATH, "Lax")
        .maxAge(Duration.ZERO)
        .build();
  }

  private ResponseCookie.ResponseCookieBuilder base(
      String name, String value, String path, String sameSite) {
    ResponseCookie.ResponseCookieBuilder builder =
        ResponseCookie.from(name, value)
            .httpOnly(true)
            .secure(secure)
            .path(path)
            .sameSite(sameSite);
    if (domain != null) {
      builder.domain(domain);
    }
    return builder;
  }
}
