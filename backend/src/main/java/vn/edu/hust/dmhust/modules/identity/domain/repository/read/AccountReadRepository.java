package vn.edu.hust.dmhust.modules.identity.domain.repository.read;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.identity.domain.UserAccount;

/** Identity persistence contract; operations participate in the caller transaction. */
public interface AccountReadRepository {
  Optional<UserAccount> findById(UUID id);

  Optional<UserAccount> findByLoginEmail(String email);

  List<UserAccount> findAllById(Iterable<UUID> ids);
}
