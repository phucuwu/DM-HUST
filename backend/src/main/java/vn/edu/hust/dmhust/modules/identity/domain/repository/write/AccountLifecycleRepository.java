package vn.edu.hust.dmhust.modules.identity.domain.repository.write;

import java.time.Instant;
import java.util.UUID;

public interface AccountLifecycleRepository {
  void lockAdministratorRole();

  boolean lockActive(UUID target);

  boolean isAdministrator(UUID target);

  int otherActiveAdministrators(UUID target);

  void deactivate(UUID actor, UUID target, Instant now);

  void reactivate(UUID actor, UUID target, Instant now);
}
