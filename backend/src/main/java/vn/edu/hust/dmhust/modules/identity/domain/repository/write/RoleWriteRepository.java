package vn.edu.hust.dmhust.modules.identity.domain.repository.write;

import vn.edu.hust.dmhust.modules.identity.domain.entity.AccountRoleEntity;
import vn.edu.hust.dmhust.modules.identity.domain.repository.read.RoleReadRepository;

/** Identity persistence contract; operations participate in the caller transaction. */
public interface RoleWriteRepository extends RoleReadRepository {
  AccountRoleEntity save(AccountRoleEntity role);

  AccountRoleEntity saveAndFlush(AccountRoleEntity role);
}
