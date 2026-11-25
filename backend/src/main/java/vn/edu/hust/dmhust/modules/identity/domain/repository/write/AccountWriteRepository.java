package vn.edu.hust.dmhust.modules.identity.domain.repository.write;

import vn.edu.hust.dmhust.modules.identity.domain.UserAccount;

/** Identity persistence contract; operations participate in the caller transaction. */
public interface AccountWriteRepository {
  UserAccount register(UserAccount account);

  UserAccount saveAndFlush(UserAccount account);
}
