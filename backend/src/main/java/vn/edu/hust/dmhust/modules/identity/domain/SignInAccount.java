package vn.edu.hust.dmhust.modules.identity.domain;

import java.time.Instant;

/**
 * Account state re-read under a share lock before a sign-in opens a session. {@code
 * temporaryPasswordExpiresAt} is set only while a temporary password must be changed (S2-F12
 * AC-S2-F12-001-04).
 */
public record SignInAccount(
    boolean active,
    Instant lockedUntil,
    int roleCount,
    String passwordHash,
    Instant temporaryPasswordExpiresAt) {

  /** An account without a temporary-password expiry. */
  public SignInAccount(boolean active, Instant lockedUntil, int roleCount, String passwordHash) {
    this(active, lockedUntil, roleCount, passwordHash, null);
  }

  /** Whether the current password is a temporary one that has expired at {@code now}. */
  public boolean temporaryPasswordExpired(Instant now) {
    return temporaryPasswordExpiresAt != null && !now.isBefore(temporaryPasswordExpiresAt);
  }
}
