package vn.edu.hust.dmhust.modules.identity.domain.repository.write;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.identity.domain.AccountRole;
import vn.edu.hust.dmhust.modules.identity.domain.LockoutPolicy;
import vn.edu.hust.dmhust.modules.identity.domain.SignInAccount;
import vn.edu.hust.dmhust.modules.identity.domain.UserAccount;

/**
 * Identity account write persistence contract, including role assignments and atomic account state
 * changes; operations participate in the caller transaction.
 */
public interface AccountWriteRepository {

  UserAccount register(UserAccount account);

  UserAccount saveAndFlush(UserAccount account);

  AccountRole saveRole(AccountRole role);

  AccountRole saveRoleAndFlush(AccountRole role);

  String correctEmail(UUID actor, UUID target, String email, Instant now);

  void lockAdministratorRole();

  boolean lockActive(UUID target);

  boolean isAdministrator(UUID target);

  int otherActiveAdministrators(UUID target);

  void deactivate(UUID actor, UUID target, Instant now);

  void reactivate(UUID actor, UUID target, Instant now);

  LockoutPolicy.State recordFailedSignIn(UUID accountId, Instant now);

  /**
   * Clears the failure count and an expired lock, writing nothing when both are already clear: an
   * update would wait for every transaction that holds the account row {@code FOR SHARE}, such as a
   * billing batch. Call it after {@link #lockForSignIn} in the same transaction, whose share lock
   * keeps failures, password changes, role changes and deactivation out until the commit.
   */
  void recordSuccessfulSignIn(UUID accountId);

  Optional<SignInAccount> lockForSignIn(UUID accountId);

  Optional<String> lockPasswordHash(UUID accountId);

  /**
   * Sets the password. {@code temporaryExpiresAt} is the expiry of a temporary password (S2-F12
   * AC-S2-F12-001-04), or {@code null} for an ordinary one.
   */
  void setPassword(
      UUID accountId,
      String hash,
      boolean mustChange,
      UUID actor,
      Instant now,
      Instant temporaryExpiresAt);

  /** The temporary-password expiry of an account whose row the caller has locked, if any. */
  Optional<Instant> temporaryPasswordExpiresAt(UUID accountId);
}
