package vn.edu.hust.dmhust.platform.ratelimit;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Objects;
import java.util.Optional;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * One-way keys for {@link RateLimiter}: HMAC-SHA-256 of a {@link RateLimitSubject} with the secret
 * {@code DMS_RATE_LIMIT_KEY} (Base64, at least 256 bits; 08-approval-record-s2-f12.md AR-6), in
 * lower-case hex. Without the secret there is no key, and the limiter fails closed. A secret that
 * is set but not valid stops startup; the message names the variable, never its value.
 */
// TRACE: US-S2-F12-011 AC-S2-F12-011-06
@Component
public final class RateLimitKeys {

  static final String SETTING = "DMS_RATE_LIMIT_KEY";
  private static final String ALGORITHM = "HmacSHA256";
  private static final int MIN_KEY_BYTES = 32;

  private final SecretKeySpec key;

  public RateLimitKeys(@Value("${" + SETTING + ":}") String secretBase64) {
    this.key = parse(secretBase64);
  }

  /** Whether a secret is configured; without one every attempt is denied. */
  public boolean configured() {
    return key != null;
  }

  /** The digest of {@code subject}, or empty when no secret is configured. */
  Optional<String> digest(RateLimitSubject subject) {
    Objects.requireNonNull(subject, "subject");
    if (key == null) {
      return Optional.empty();
    }
    try {
      Mac mac = Mac.getInstance(ALGORITHM);
      mac.init(key);
      byte[] digest = mac.doFinal(subject.material().getBytes(StandardCharsets.UTF_8));
      return Optional.of(HexFormat.of().formatHex(digest));
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException(ALGORITHM + " is not available", e);
    }
  }

  private static SecretKeySpec parse(String secretBase64) {
    if (secretBase64 == null || secretBase64.isBlank()) {
      return null;
    }
    byte[] bytes;
    try {
      bytes = Base64.getDecoder().decode(secretBase64.strip());
    } catch (IllegalArgumentException e) {
      throw new IllegalStateException(SETTING + " is not valid Base64");
    }
    if (bytes.length < MIN_KEY_BYTES) {
      throw new IllegalStateException(SETTING + " must be at least 256 bits");
    }
    return new SecretKeySpec(bytes, ALGORITHM);
  }
}
