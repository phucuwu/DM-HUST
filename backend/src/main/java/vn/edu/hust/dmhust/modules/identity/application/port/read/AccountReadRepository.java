package vn.edu.hust.dmhust.modules.identity.application.port.read;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.identity.domain.AccountRole;
import vn.edu.hust.dmhust.modules.identity.domain.UserAccount;

/** Identity account and role read persistence contract; participates in the caller transaction. */
public interface AccountReadRepository {

  Optional<UserAccount> findById(UUID id);

  Optional<UserAccount> findByLoginEmail(String email);

  List<UserAccount> findAllById(Iterable<UUID> ids);

  List<AccountRole> findRolesByAccountId(UUID accountId);
}
