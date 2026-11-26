package vn.edu.hust.dmhust.modules.identity.application.port.read;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.identity.domain.SessionAccount;

/**
 * Identity read-only session persistence port; operations participate in the caller transaction.
 */
public interface SessionReadRepository {

  Optional<SessionAccount> peekSession(UUID sessionId, UUID accountId, Instant now);

  Optional<RefreshOwnerRow> refreshOwner(String tokenHash);
}
