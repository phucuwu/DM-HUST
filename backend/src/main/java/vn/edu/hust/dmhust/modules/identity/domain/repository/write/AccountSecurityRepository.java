package vn.edu.hust.dmhust.modules.identity.domain.repository.write;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.identity.domain.LockoutPolicy;

/** Identity persistence contract; operations participate in the caller transaction. */
public interface AccountSecurityRepository {
  record SignInAccount(boolean active, Instant lockedUntil, int roleCount, String passwordHash) {}

  LockoutPolicy.State recordFailedSignIn(UUID accountId, Instant now);

  void recordSuccessfulSignIn(UUID accountId);

  Optional<SignInAccount> lockForSignIn(UUID accountId);

  Optional<String> lockPasswordHash(UUID accountId);

  void setPassword(UUID accountId, String hash, boolean mustChange, UUID actor, Instant now);
}
