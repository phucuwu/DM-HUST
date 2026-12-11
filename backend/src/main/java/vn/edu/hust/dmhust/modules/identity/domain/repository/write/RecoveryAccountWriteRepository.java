package vn.edu.hust.dmhust.modules.identity.domain.repository.write;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.identity.domain.RecoveryAccount;

/**
 * The account writes of the recovery flows (S2-F12 slice S5), kept narrow: lock the account and
 * apply a recovered or replacement password. Operations join the caller's transaction.
 */
public interface RecoveryAccountWriteRepository {

  /** Locks the account row {@code FOR UPDATE}; empty for an unknown id. */
  Optional<RecoveryAccount> lockForRecovery(UUID accountId);

  /**
   * Applies a password chosen through recovery, by the owner as actor. {@code temporaryExpiresAt}
   * is the expiry of a replacement temporary password, or {@code null} for the owner's own one.
   */
  void applyPassword(
      UUID accountId, String hash, boolean mustChange, Instant now, Instant temporaryExpiresAt);
}
