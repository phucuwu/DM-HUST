package vn.edu.hust.dmhust.modules.identity.infrastructure.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Refresh credentials of SD-03: an opaque 256-bit random value, sent to the browser once and stored
 * only as its SHA-256 (64 hex characters).
 */
// TRACE: US-S1-F02-003 AC-S1-F02-003-05
public final class RefreshTokens {

  private static final SecureRandom RANDOM = new SecureRandom();

  private RefreshTokens() {}

  /** A new refresh token, Base64URL without padding. */
  public static String generate() {
    byte[] value = new byte[32];
    RANDOM.nextBytes(value);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(value);
  }

  /** The stored form of {@code token}. */
  public static String hash(String token) {
    try {
      MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
      return HexFormat.of().formatHex(sha256.digest(token.getBytes(StandardCharsets.US_ASCII)));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 is unavailable", e);
    }
  }
}
