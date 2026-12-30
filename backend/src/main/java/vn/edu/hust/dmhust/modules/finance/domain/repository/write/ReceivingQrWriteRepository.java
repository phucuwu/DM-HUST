package vn.edu.hust.dmhust.modules.finance.domain.repository.write;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface ReceivingQrWriteRepository {
  record Destination(String bank, String beneficiary, String accountNumber) {}

  Optional<Destination> destination(UUID versionId);

  boolean insert(UUID versionId, byte[] png, UUID actor, Instant recordedAt);
}
