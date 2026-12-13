package vn.edu.hust.dmhust.modules.finance.application.port.read;

import java.util.Optional;
import java.util.UUID;

/** Finance-owned snapshot only; callers must check operation and resource authorization first. */
public interface EvidenceReadRepository {
  Optional<EvidenceRow> find(UUID id);

  Optional<byte[]> content(UUID id);
}
