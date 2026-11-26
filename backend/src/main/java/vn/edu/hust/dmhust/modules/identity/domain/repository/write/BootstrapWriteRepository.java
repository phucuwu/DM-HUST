package vn.edu.hust.dmhust.modules.identity.domain.repository.write;

import java.time.Instant;
import java.util.UUID;

/**
 * Startup-only write contract for the single {@code system_bootstrap} marker row; operations
 * participate in the caller transaction.
 */
public interface BootstrapWriteRepository {
  boolean completed(String key);

  void complete(String key, UUID id, Instant now);
}
