package vn.edu.hust.dmhust.modules.identity.domain.repository.write;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Identity persistence contract; operations participate in the caller transaction. */
public interface SessionWriteRepository {
  record SessionAccount(String classification, boolean mustChangePassword) {}

  Optional<SessionAccount> touchSession(UUID sessionId, UUID accountId, Instant now);

  int revokeSessions(UUID accountId, String reason, Instant now);

  int revokeSessionsExcept(UUID accountId, UUID keepSessionId, String reason, Instant now);

  int revokeSession(UUID sessionId, String reason, Instant now);

  Optional<UUID> rotateRefreshToken(String oldHash, String newHash, Instant now);

  void openSession(UUID sessionId, UUID accountId, String refreshHash, Instant now);
}
