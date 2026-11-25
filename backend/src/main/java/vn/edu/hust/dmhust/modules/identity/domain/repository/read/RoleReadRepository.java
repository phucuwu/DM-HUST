package vn.edu.hust.dmhust.modules.identity.domain.repository.read;

import java.util.List;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.identity.domain.AccountRole;

/** Identity persistence contract; operations participate in the caller transaction. */
public interface RoleReadRepository {
  List<AccountRole> findByAccountId(UUID accountId);
}
