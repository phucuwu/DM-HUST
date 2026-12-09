package vn.edu.hust.dmhust.modules.identity.application.account;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.modules.identity.application.port.read.AccountReadRepository;
import vn.edu.hust.dmhust.modules.identity.application.port.read.AccountStatusRow;
import vn.edu.hust.dmhust.modules.identity.contract.AccountStatusQuery;
import vn.edu.hust.dmhust.modules.identity.contract.Classification;
import vn.edu.hust.dmhust.modules.identity.domain.UserAccount;

/**
 * Account status for other modules (S2-F12 contract C-01, section 6): classification and Active
 * state only, never credentials or roles. The locked reads join the caller's transaction and hold
 * {@code user_account FOR SHARE} until it ends.
 */
@Service
public class ReadAccountStatusHandler implements AccountStatusQuery {

  /** The most ids one call accepts (contract C-01, section 3.3). */
  static final int MAX_IDS = 1000;

  private final AccountReadRepository accounts;

  public ReadAccountStatusHandler(AccountReadRepository accounts) {
    this.accounts = accounts;
  }

  @Override
  @Transactional(readOnly = true)
  public Optional<AccountStatus> find(UUID accountId) {
    Objects.requireNonNull(accountId, "accountId");
    return accounts.findById(accountId).map(ReadAccountStatusHandler::status);
  }

  @Override
  @Transactional(readOnly = true)
  public Map<UUID, AccountStatus> findAll(Collection<UUID> accountIds) {
    Set<UUID> ids = distinct(accountIds);
    Map<UUID, AccountStatus> found = new LinkedHashMap<>();
    if (ids.isEmpty()) {
      return found;
    }
    for (UserAccount account : accounts.findAllById(ids)) {
      found.put(account.id(), status(account));
    }
    return found;
  }

  // TRACE: US-S2-F12-009 AC-S2-F12-009-03
  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public Optional<AccountStatus> lockForShare(UUID accountId) {
    Objects.requireNonNull(accountId, "accountId");
    return accounts.statusForShare(accountId).map(ReadAccountStatusHandler::status);
  }

  // TRACE: US-S2-F12-009 AC-S2-F12-009-03
  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public Map<UUID, AccountStatus> lockAllForShare(Collection<UUID> accountIds) {
    Set<UUID> ids = distinct(accountIds);
    Map<UUID, AccountStatus> locked = new LinkedHashMap<>();
    if (ids.isEmpty()) {
      return locked;
    }
    List<AccountStatusRow> rows = accounts.statusesForShare(ids);
    for (AccountStatusRow row : rows) {
      locked.put(row.id(), status(row));
    }
    return locked;
  }

  /** The distinct ids, after the null and size checks of contract C-01, section 3.4. */
  static Set<UUID> distinct(Collection<UUID> accountIds) {
    Objects.requireNonNull(accountIds, "accountIds");
    Set<UUID> ids = new LinkedHashSet<>();
    for (UUID id : accountIds) {
      ids.add(Objects.requireNonNull(id, "accountIds element"));
    }
    if (ids.size() > MAX_IDS) {
      throw new IllegalArgumentException(
          "At most " + MAX_IDS + " account ids per call, got " + ids.size());
    }
    return ids;
  }

  private static AccountStatus status(UserAccount account) {
    return new AccountStatus(account.id(), contract(account.classification()), account.active());
  }

  private static AccountStatus status(AccountStatusRow row) {
    return new AccountStatus(row.id(), contract(row.classification()), row.active());
  }

  private static Classification contract(
      vn.edu.hust.dmhust.modules.identity.domain.Classification classification) {
    return Classification.valueOf(classification.name());
  }
}
