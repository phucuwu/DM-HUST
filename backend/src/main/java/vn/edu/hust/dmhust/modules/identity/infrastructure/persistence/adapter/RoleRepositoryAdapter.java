package vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.adapter;

import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.identity.domain.entity.AccountRoleEntity;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.RoleWriteRepository;
import vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.write.AccountRoleJpaRepository;

@Repository
public class RoleRepositoryAdapter implements RoleWriteRepository {
  private final AccountRoleJpaRepository jpa;

  public RoleRepositoryAdapter(AccountRoleJpaRepository jpa) {
    this.jpa = jpa;
  }

  @Override
  public List<AccountRoleEntity> findByAccountId(UUID accountId) {
    return jpa.findByAccountId(accountId);
  }

  @Override
  public AccountRoleEntity save(AccountRoleEntity role) {
    return jpa.save(role);
  }

  @Override
  public AccountRoleEntity saveAndFlush(AccountRoleEntity role) {
    return jpa.saveAndFlush(role);
  }
}
