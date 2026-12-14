package vn.edu.hust.dmhust.modules.identity.api.port;

import java.util.UUID;

/** Issues and expires credential cookie header values for authenticated sessions. */
public interface AuthCookieDelivery {

  String REFRESH_COOKIE = "refresh_token";

  /** Binds a Google authorization to the browser that started it (S2-F12 slice S10). */
  String GOOGLE_BINDING_COOKIE = "google_binding";

  CookiePair issue(UUID accountId, UUID sessionId, String refreshToken);

  CookiePair expire();

  /** The Set-Cookie value of the Google binding cookie (HttpOnly, SameSite=Lax, 10 minutes). */
  String googleBinding(String value);

  /** The Set-Cookie value that removes the Google binding cookie. */
  String expiredGoogleBinding();

  record CookiePair(String accessHeader, String refreshHeader) {}
}
