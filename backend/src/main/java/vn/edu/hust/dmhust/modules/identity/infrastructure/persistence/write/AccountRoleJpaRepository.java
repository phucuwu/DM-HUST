package vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.write;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.entity.AccountRoleEntity;
import vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.entity.AccountRoleId;

/** Roles held by accounts; read on every request, never taken from token claims. */
public interface AccountRoleJpaRepository extends JpaRepository<AccountRoleEntity, AccountRoleId> {

  List<AccountRoleEntity> findByAccountId(UUID accountId);
}
