package vn.edu.hust.dmhust.modules.identity.domain.repository.write;

import java.util.List;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.identity.domain.AccountRole;

/** Identity persistence contract; operations participate in the caller transaction. */
public interface RoleWriteRepository {
  List<AccountRole> findByAccountId(UUID accountId);

  AccountRole save(AccountRole role);

  AccountRole saveAndFlush(AccountRole role);
}
