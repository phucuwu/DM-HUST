package vn.edu.hust.dmhust.modules.identity.domain.repository.write;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.identity.domain.repository.read.SessionReadRepository;

/** Identity persistence contract; operations participate in the caller transaction. */
public interface SessionWriteRepository extends SessionReadRepository {
  Optional<SessionAccount> touchSession(UUID sessionId, UUID accountId, Instant now);

  int revokeSessions(UUID accountId, String reason, Instant now);

  int revokeSessionsExcept(UUID accountId, UUID keepSessionId, String reason, Instant now);

  int revokeSession(UUID sessionId, String reason, Instant now);

  Optional<UUID> rotateRefreshToken(String oldHash, String newHash, Instant now);

  void openSession(UUID sessionId, UUID accountId, String refreshHash, Instant now);
}
