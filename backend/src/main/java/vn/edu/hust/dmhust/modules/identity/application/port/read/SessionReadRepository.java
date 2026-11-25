package vn.edu.hust.dmhust.modules.identity.application.port.read;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.SessionWriteRepository.SessionAccount;

/** Identity read-only persistence port; operations participate in the caller transaction. */
public interface SessionReadRepository {
  record RefreshOwner(UUID sessionId, UUID accountId) {}

  Optional<SessionAccount> peekSession(UUID sessionId, UUID accountId, Instant now);

  Optional<RefreshOwner> refreshOwner(String tokenHash);
}
