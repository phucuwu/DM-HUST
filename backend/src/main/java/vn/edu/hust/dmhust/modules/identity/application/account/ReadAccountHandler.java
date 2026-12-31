package vn.edu.hust.dmhust.modules.identity.application.account;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.modules.identity.application.error.IdentityErrorCode;
import vn.edu.hust.dmhust.modules.identity.application.port.read.AccountContactRow;
import vn.edu.hust.dmhust.modules.identity.application.port.read.AccountReadRepository;
import vn.edu.hust.dmhust.modules.identity.application.port.read.AccountSummaryRow;
import vn.edu.hust.dmhust.modules.identity.contract.AccountDirectory;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.StudentAccessGate;
import vn.edu.hust.dmhust.modules.identity.contract.StudentAccessGate.ProfileGateState;
import vn.edu.hust.dmhust.modules.identity.domain.Classification;
import vn.edu.hust.dmhust.modules.identity.domain.UserAccount;
import vn.edu.hust.dmhust.platform.error.DomainException;

/** Read-only account queries for {@code Me} and {@link AccountDirectory}. */
// TRACE: US-S1-F02-011 AC-S1-F02-011-06
@Service
@Transactional(readOnly = true)
public class ReadAccountHandler implements AccountDirectory {

  private final AccountReadRepository accounts;
  private final ObjectProvider<StudentAccessGate> gate;

  public ReadAccountHandler(
      AccountReadRepository accounts, ObjectProvider<StudentAccessGate> gate) {
    this.accounts = accounts;
    this.gate = gate;
  }

  /**
   * The signed-in user's own account as the {@code Me} schema shows it: never a hash, token, lock
   * or counter. Projects only non-secret columns and sorted role codes in one query.
   *
   * @throws DomainException {@code AUTH_REQUIRED} when the account no longer exists
   */
  public AccountViewResult describe(UUID accountId) {
    AccountSummaryRow account =
        accounts
            .findSummaryById(accountId)
            .orElseThrow(IdentityErrorCode.AUTH_REQUIRED::toException);
    return new AccountViewResult(
        account.id(),
        account.loginEmail(),
        account.classification(),
        nameOf(account.id(), account.classification(), account.fullName()),
        account.roleCodes(),
        account.mustChangePassword(),
        profileStatusOf(account.id(), account.classification()));
  }

  /**
   * Same {@code Me} view, reusing the classification, roles and {@code mustChangePassword} already
   * loaded by session authentication on this request.
   */
  public AccountViewResult describe(CurrentAccount account) {
    AccountContactRow contact =
        accounts
            .findContactById(account.accountId())
            .orElseThrow(IdentityErrorCode.AUTH_REQUIRED::toException);
    Classification classification = Classification.valueOf(account.classification().name());
    List<String> roleCodes = account.roles().stream().map(Enum::name).sorted().toList();
    return new AccountViewResult(
        account.accountId(),
        contact.loginEmail(),
        classification,
        nameOf(account.accountId(), classification, contact.fullName()),
        roleCodes,
        account.mustChangePassword(),
        profileStatusOf(account.accountId(), classification));
  }

  /** A student account has no name of its own; the name is in the student profile. */
  private String nameOf(UUID accountId, Classification classification, String accountName) {
    if (accountName != null || classification != Classification.STUDENT) {
      return accountName;
    }
    StudentAccessGate studentGate = gate.getIfAvailable();
    return studentGate == null ? null : studentGate.fullNameOf(accountId).orElse(null);
  }

  private String profileStatusOf(UUID accountId, Classification classification) {
    if (classification != Classification.STUDENT) {
      return null;
    }
    StudentAccessGate studentGate = gate.getIfAvailable();
    return (studentGate == null ? ProfileGateState.NOT_SUBMITTED : studentGate.stateFor(accountId))
        .name();
  }

  @Override
  public Map<UUID, String> emailsOf(Collection<UUID> accountIds) {
    Map<UUID, String> emails = new LinkedHashMap<>();
    for (UserAccount account : accounts.findAllById(accountIds)) {
      emails.put(account.id(), account.loginEmail());
    }
    return emails;
  }
}
