package vn.edu.hust.dmhust.modules.identity.domain.repository.write;

import java.time.Instant;
import java.util.UUID;

public interface AccountEmailRepository {
  String correctEmail(UUID actor, UUID target, String email, Instant now);
}
