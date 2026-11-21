package vn.edu.hust.dmhust.modules.identity.infrastructure.persistence;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Roles held by accounts; read on every request, never taken from token claims. */
public interface AccountRoleRepository extends JpaRepository<AccountRoleEntity, AccountRoleId> {

  List<AccountRoleEntity> findByAccountId(UUID accountId);
}
