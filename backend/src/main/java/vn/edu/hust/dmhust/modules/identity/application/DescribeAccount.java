package vn.edu.hust.dmhust.modules.identity.application;

import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import vn.edu.hust.dmhust.modules.identity.api.StudentAccessGate;
import vn.edu.hust.dmhust.modules.identity.api.StudentAccessGate.ProfileGateState;
import vn.edu.hust.dmhust.modules.identity.domain.Classification;
import vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.AccountRoleEntity;
import vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.AccountRoleRepository;
import vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.UserAccountEntity;
import vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.UserAccountRepository;
import vn.edu.hust.dmhust.modules.identity.infrastructure.web.IdentityErrorCode;
import vn.edu.hust.dmhust.modules.identity.infrastructure.web.IdentityException;

/**
 * The signed-in user's own account as the {@code Me} schema shows it: never a hash, token, lock or
 * counter. A Student's profile state comes from {@link StudentAccessGate}; it is {@code
 * NOT_SUBMITTED} until the student module provides the gate (US13). Staff have none.
 */
// TRACE: US-S1-F02-011 AC-S1-F02-011-06
@Service
public class DescribeAccount {

  /** The {@code Me} view. {@code roles} are sorted; {@code profileStatus} is null for Staff. */
  public record AccountView(
      UUID accountId,
      String email,
      Classification classification,
      String fullName,
      List<String> roles,
      boolean mustChangePassword,
      String profileStatus) {}

  private final UserAccountRepository accounts;
  private final AccountRoleRepository roles;
  private final ObjectProvider<StudentAccessGate> gate;

  public DescribeAccount(
      UserAccountRepository accounts,
      AccountRoleRepository roles,
      ObjectProvider<StudentAccessGate> gate) {
    this.accounts = accounts;
    this.roles = roles;
    this.gate = gate;
  }

  /**
   * @throws IdentityException {@code AUTH_REQUIRED} when the account no longer exists
   */
  public AccountView describe(UUID accountId) {
    UserAccountEntity account =
        accounts
            .findById(accountId)
            .orElseThrow(() -> new IdentityException(IdentityErrorCode.AUTH_REQUIRED));
    List<String> roleCodes =
        roles.findByAccountId(accountId).stream()
            .map(AccountRoleEntity::getRoleCode)
            .map(Enum::name)
            .sorted()
            .toList();
    String profileStatus = null;
    if (account.getClassification() == Classification.STUDENT) {
      StudentAccessGate studentGate = gate.getIfAvailable();
      profileStatus =
          (studentGate == null ? ProfileGateState.NOT_SUBMITTED : studentGate.stateFor(accountId))
              .name();
    }
    return new AccountView(
        accountId,
        account.getLoginEmail(),
        account.getClassification(),
        account.getFullName(),
        roleCodes,
        account.isMustChangePassword(),
        profileStatus);
  }
}
