package vn.edu.hust.dmhust.modules.identity.infrastructure.security;

import java.util.UUID;
import vn.edu.hust.dmhust.modules.identity.api.port.AuthCookieDelivery;

/** Adapts {@link DmsJwtCodec} and {@link AuthCookies} to {@link AuthCookieDelivery}. */
public class CookieAuthDelivery implements AuthCookieDelivery {

  private final DmsJwtCodec codec;
  private final AuthCookies cookies;

  public CookieAuthDelivery(DmsJwtCodec codec, AuthCookies cookies) {
    this.codec = codec;
    this.cookies = cookies;
  }

  @Override
  public CookiePair issue(UUID accountId, UUID sessionId, String refreshToken) {
    String accessToken = codec.encode(accountId, sessionId);
    return new CookiePair(
        cookies.access(accessToken).toString(), cookies.refresh(refreshToken).toString());
  }

  @Override
  public CookiePair expire() {
    return new CookiePair(cookies.expiredAccess().toString(), cookies.expiredRefresh().toString());
  }

  @Override
  public String googleBinding(String value) {
    return cookies.googleBinding(value).toString();
  }

  @Override
  public String expiredGoogleBinding() {
    return cookies.expiredGoogleBinding().toString();
  }
}
