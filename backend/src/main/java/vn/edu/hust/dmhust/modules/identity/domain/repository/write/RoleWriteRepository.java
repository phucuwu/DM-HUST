package vn.edu.hust.dmhust.modules.identity.domain.repository.write;

import vn.edu.hust.dmhust.modules.identity.domain.AccountRole;

/** Identity persistence contract; operations participate in the caller transaction. */
public interface RoleWriteRepository {
  AccountRole save(AccountRole role);

  AccountRole saveAndFlush(AccountRole role);
}
