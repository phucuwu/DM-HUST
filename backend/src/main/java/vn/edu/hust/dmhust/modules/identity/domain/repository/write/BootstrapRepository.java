package vn.edu.hust.dmhust.modules.identity.domain.repository.write;

import java.time.Instant;
import java.util.UUID;

public interface BootstrapRepository {
  boolean completed(String key);

  void complete(String key, UUID id, Instant now);
}
