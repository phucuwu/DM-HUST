package vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.adapter;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.identity.application.port.read.AccountReadRepository;
import vn.edu.hust.dmhust.modules.identity.domain.AccountRole;
import vn.edu.hust.dmhust.modules.identity.domain.UserAccount;
import vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.entity.AccountRoleEntity;
import vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.entity.UserAccountEntity;
import vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.jpa.AccountRoleJpaRepository;
import vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.jpa.UserAccountJpaRepository;

/** Read-only adapter for {@code user_account} and {@code account_role}. */
@Repository
public class AccountReadRepositoryAdapter implements AccountReadRepository {

  private final UserAccountJpaRepository accounts;
  private final AccountRoleJpaRepository roles;

  public AccountReadRepositoryAdapter(
      UserAccountJpaRepository accounts, AccountRoleJpaRepository roles) {
    this.accounts = accounts;
    this.roles = roles;
  }

  @Override
  public Optional<UserAccount> findById(UUID id) {
    return accounts.findById(id).map(UserAccountEntity::toDomain);
  }

  @Override
  public Optional<UserAccount> findByLoginEmail(String email) {
    return accounts.findByLoginEmail(email).map(UserAccountEntity::toDomain);
  }

  @Override
  public List<UserAccount> findAllById(Iterable<UUID> ids) {
    return accounts.findAllById(ids).stream().map(UserAccountEntity::toDomain).toList();
  }

  @Override
  public List<AccountRole> findRolesByAccountId(UUID accountId) {
    return roles.findByAccountId(accountId).stream().map(AccountRoleEntity::toDomain).toList();
  }
}
