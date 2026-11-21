package vn.edu.hust.dmhust.support;

import java.security.SecureRandom;
import java.util.Base64;

/**
 * Signing keys for tests. They sign test tokens only and must never be used anywhere else. The
 * fixed key is the same one {@code application-test.yml} gives {@code DMS_JWT_SIGNING_KEY}.
 */
public final class TestKeys {

  /** Test-only HS256 key (256 bits). */
  public static final String JWT_SIGNING_KEY = "Rcd+d7PVi29THUQ/Ra6YnJB2ygBpHQB0XjUongUkMWo=";

  private TestKeys() {}

  /** A fresh random 256-bit key, Base64-encoded, for a test that starts its own application. */
  public static String randomJwtKey() {
    byte[] key = new byte[32];
    new SecureRandom().nextBytes(key);
    return Base64.getEncoder().encodeToString(key);
  }
}
