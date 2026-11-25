package vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.adapter;

import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.identity.domain.AccountRole;
import vn.edu.hust.dmhust.modules.identity.domain.repository.read.RoleReadRepository;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.RoleWriteRepository;
import vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.entity.AccountRoleEntity;
import vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.write.AccountRoleJpaRepository;

@Repository
public class RoleRepositoryAdapter implements RoleReadRepository, RoleWriteRepository {
  private final AccountRoleJpaRepository jpa;

  public RoleRepositoryAdapter(AccountRoleJpaRepository jpa) {
    this.jpa = jpa;
  }

  @Override
  public List<AccountRole> findByAccountId(UUID accountId) {
    return jpa.findByAccountId(accountId).stream().map(AccountRoleEntity::toDomain).toList();
  }

  @Override
  public AccountRole save(AccountRole role) {
    return jpa.save(AccountRoleEntity.fromDomain(role)).toDomain();
  }

  @Override
  public AccountRole saveAndFlush(AccountRole role) {
    return jpa.saveAndFlush(AccountRoleEntity.fromDomain(role)).toDomain();
  }
}
