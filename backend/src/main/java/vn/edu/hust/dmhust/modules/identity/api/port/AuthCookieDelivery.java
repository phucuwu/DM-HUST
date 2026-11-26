package vn.edu.hust.dmhust.modules.identity.api.port;

import java.util.UUID;

/** Issues and expires credential cookie header values for authenticated sessions. */
public interface AuthCookieDelivery {

  String REFRESH_COOKIE = "refresh_token";

  CookiePair issue(UUID accountId, UUID sessionId, String refreshToken);

  CookiePair expire();

  record CookiePair(String accessHeader, String refreshHeader) {}
}
