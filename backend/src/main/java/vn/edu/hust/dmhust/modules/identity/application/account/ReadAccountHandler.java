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
import vn.edu.hust.dmhust.modules.identity.application.port.read.AccountReadRepository;
import vn.edu.hust.dmhust.modules.identity.contract.AccountDirectory;
import vn.edu.hust.dmhust.modules.identity.contract.StudentAccessGate;
import vn.edu.hust.dmhust.modules.identity.contract.StudentAccessGate.ProfileGateState;
import vn.edu.hust.dmhust.modules.identity.domain.AccountRole;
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
   * or counter.
   *
   * @throws DomainException {@code AUTH_REQUIRED} when the account no longer exists
   */
  public AccountViewResult describe(UUID accountId) {
    UserAccount account =
        accounts.findById(accountId).orElseThrow(IdentityErrorCode.AUTH_REQUIRED::toException);
    List<String> roleCodes =
        accounts.findRolesByAccountId(accountId).stream()
            .map(AccountRole::roleCode)
            .map(Enum::name)
            .sorted()
            .toList();
    String profileStatus = null;
    String fullName = account.fullName();
    if (account.classification() == Classification.STUDENT) {
      StudentAccessGate studentGate = gate.getIfAvailable();
      profileStatus =
          (studentGate == null ? ProfileGateState.NOT_SUBMITTED : studentGate.stateFor(accountId))
              .name();
      // A student account has no name of its own; the name is in the student profile.
      if (fullName == null && studentGate != null) {
        fullName = studentGate.fullNameOf(accountId).orElse(null);
      }
    }
    return new AccountViewResult(
        accountId,
        account.loginEmail(),
        account.classification(),
        fullName,
        roleCodes,
        account.mustChangePassword(),
        profileStatus);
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
