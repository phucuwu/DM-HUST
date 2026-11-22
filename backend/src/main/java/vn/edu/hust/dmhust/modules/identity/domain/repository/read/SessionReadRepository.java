package vn.edu.hust.dmhust.modules.identity.domain.repository.read;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Identity persistence contract; operations participate in the caller transaction. */
public interface SessionReadRepository {
  record SessionAccount(String classification, boolean mustChangePassword) {}

  record RefreshOwner(UUID sessionId, UUID accountId) {}

  Optional<SessionAccount> peekSession(UUID sessionId, UUID accountId, Instant now);

  Optional<RefreshOwner> refreshOwner(String tokenHash);
}
