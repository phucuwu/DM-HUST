package vn.edu.hust.dmhust.modules.finance.domain;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Lowercase hexadecimal SHA-256 of a whole value. Finance request fingerprints are stored and
 * compared on replay, so each caller keeps its own payload format; only the hashing lives here
 * (S3-F19 RF-03).
 */
public final class Sha256 {

  private Sha256() {}

  /** SHA-256 of the UTF-8 bytes of {@code text}, as 64 lowercase hex digits. */
  // TRACE: US-S3-F19-003 AC-S3-F19-003-02
  public static String hex(CharSequence text) {
    return hex(text.toString().getBytes(StandardCharsets.UTF_8));
  }

  /** SHA-256 of {@code bytes}, as 64 lowercase hex digits. */
  // TRACE: US-S3-F19-003 AC-S3-F19-003-02
  public static String hex(byte[] bytes) {
    try {
      return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    } catch (NoSuchAlgorithmException error) {
      throw new IllegalStateException("SHA-256 unavailable", error);
    }
  }
}
