package vn.edu.hust.dmhust.modules.identity.domain.repository.read;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.identity.domain.entity.UserAccountEntity;

/** Identity persistence contract; operations participate in the caller transaction. */
public interface AccountReadRepository {
  Optional<UserAccountEntity> findById(UUID id);

  Optional<UserAccountEntity> findByLoginEmail(String email);

  List<UserAccountEntity> findAllById(Iterable<UUID> ids);
}
