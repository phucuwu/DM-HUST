package vn.edu.hust.dmhust.modules.identity.contract;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Account status for other modules (S2-F12 contract C-01, section 6). It never exposes credentials
 * or roles. The student module uses it to answer {@code StudentEligibility}; housing will use it
 * for building assignments.
 */
public interface AccountStatusQuery {

  /** Classification and status of one account. */
  record AccountStatus(UUID accountId, Classification classification, boolean active) {}

  /** Snapshot; empty for an unknown id. Takes no lock. */
  Optional<AccountStatus> find(UUID accountId);

  /** Snapshot of each existing account among {@code accountIds}; unknown ids are absent. */
  Map<UUID, AccountStatus> findAll(Collection<UUID> accountIds);

  /**
   * Takes {@code user_account FOR SHARE} in the caller's transaction (MANDATORY propagation) and
   * holds it until that transaction ends. Empty for an unknown id.
   */
  Optional<AccountStatus> lockForShare(UUID accountId);

  /**
   * Takes {@code user_account FOR SHARE} for every existing id, in one statement in ascending id
   * order, in the caller's transaction (MANDATORY propagation). Unknown ids are absent; at most
   * 1000 ids.
   *
   * @throws IllegalArgumentException above 1000 distinct ids, before any lock
   */
  Map<UUID, AccountStatus> lockAllForShare(Collection<UUID> accountIds);
}
