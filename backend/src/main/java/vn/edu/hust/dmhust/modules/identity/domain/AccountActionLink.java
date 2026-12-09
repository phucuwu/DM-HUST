package vn.edu.hust.dmhust.modules.identity.domain;

import java.time.Instant;
import java.util.UUID;

/**
 * One emailed single-use link (S2-F12 research R-10): a password reset, or the inbox confirmation
 * of a temporary-password replacement. Only the digest of its secret is stored.
 */
public record AccountActionLink(
    UUID id,
    UUID accountId,
    Purpose purpose,
    Instant issuedAt,
    Instant expiresAt,
    Instant consumedAt,
    Instant invalidatedAt) {

  /** What the link does. */
  public enum Purpose {
    PASSWORD_RESET,
    REPLACEMENT_CONFIRMATION
  }

  /** Why an open link stopped working without being used. */
  public enum EndReason {
    SUPERSEDED,
    DEACTIVATED,
    FLOW_ENDED
  }

  /** How long a link stays valid after issuance (P-03; AC-S2-F12-005-01). */
  public static final java.time.Duration LIFETIME = java.time.Duration.ofHours(1);

  /** Neither used nor ended, and {@code now} before its expiry. */
  public boolean usableAt(Instant now) {
    return consumedAt == null && invalidatedAt == null && now.isBefore(expiresAt);
  }
}
