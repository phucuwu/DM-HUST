package vn.edu.hust.dmhust.platform.ratelimit;

import java.net.InetAddress;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/**
 * What a limit counts against: an email address, a network address or an account. The raw value
 * only feeds the HMAC of {@link RateLimitKeys}; it is never stored or logged, and {@link
 * #toString()} shows the kind only (AC-S2-F12-011-06).
 */
public final class RateLimitSubject {

  private final String kind;
  private final String normalized;

  private RateLimitSubject(String kind, String normalized) {
    this.kind = kind;
    this.normalized = normalized;
  }

  /** An email address, trimmed and lower-cased. */
  public static RateLimitSubject email(String email) {
    Objects.requireNonNull(email, "email");
    return new RateLimitSubject("email", email.strip().toLowerCase(Locale.ROOT));
  }

  /** A network address in its canonical text form. */
  public static RateLimitSubject address(InetAddress address) {
    Objects.requireNonNull(address, "address");
    return new RateLimitSubject("address", address.getHostAddress());
  }

  /** An account. */
  public static RateLimitSubject account(UUID accountId) {
    Objects.requireNonNull(accountId, "accountId");
    return new RateLimitSubject("account", accountId.toString());
  }

  /** The text the HMAC is computed over: the kind, a colon and the normalized value. */
  String material() {
    return kind + ":" + normalized;
  }

  @Override
  public boolean equals(Object other) {
    return other instanceof RateLimitSubject that
        && kind.equals(that.kind)
        && normalized.equals(that.normalized);
  }

  @Override
  public int hashCode() {
    return Objects.hash(kind, normalized);
  }

  @Override
  public String toString() {
    return "RateLimitSubject[" + kind + "]";
  }
}
