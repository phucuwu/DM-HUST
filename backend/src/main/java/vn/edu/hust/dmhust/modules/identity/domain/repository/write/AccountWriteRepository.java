package vn.edu.hust.dmhust.modules.identity.domain.repository.write;

import vn.edu.hust.dmhust.modules.identity.domain.entity.UserAccountEntity;
import vn.edu.hust.dmhust.modules.identity.domain.repository.read.AccountReadRepository;

/** Identity persistence contract; operations participate in the caller transaction. */
public interface AccountWriteRepository extends AccountReadRepository {
  UserAccountEntity register(UserAccountEntity account);

  UserAccountEntity saveAndFlush(UserAccountEntity account);
}
