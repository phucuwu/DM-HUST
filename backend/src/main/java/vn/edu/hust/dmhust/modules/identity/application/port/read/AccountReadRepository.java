package vn.edu.hust.dmhust.modules.identity.application.port.read;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.identity.domain.AccountRole;
import vn.edu.hust.dmhust.modules.identity.domain.UserAccount;

/**
 * Identity account and role read persistence contract; participates in the caller transaction. The
 * {@code ForShare} reads take a share row lock, which changes no state but blocks a concurrent
 * update of the row until the caller's transaction ends.
 */
public interface AccountReadRepository {

  Optional<UserAccount> findById(UUID id);

  /** Non-secret {@code Me} projection with sorted role codes; never loads {@code password_hash}. */
  Optional<AccountSummaryRow> findSummaryById(UUID id);

  /** Non-secret contact fields for callers that already hold {@code CurrentAccount}. */
  Optional<AccountContactRow> findContactById(UUID id);

  /** Reads {@code password_hash} without locking so Argon2id runs outside any transaction. */
  Optional<String> findPasswordHashById(UUID id);

  Optional<UserAccount> findByLoginEmail(String email);

  List<UserAccount> findAllById(Iterable<UUID> ids);

  List<AccountRole> findRolesByAccountId(UUID accountId);

  /**
   * Reads the account's classification and status and holds a share lock on the row until the end
   * of the caller's transaction. Empty for an unknown id.
   */
  Optional<AccountStatusRow> statusForShare(UUID accountId);

  /**
   * The same for several accounts, locked in one statement in ascending id order; unknown ids are
   * absent.
   */
  List<AccountStatusRow> statusesForShare(Collection<UUID> accountIds);
}
