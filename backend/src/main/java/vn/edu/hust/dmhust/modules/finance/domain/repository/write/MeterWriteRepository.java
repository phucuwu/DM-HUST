package vn.edu.hust.dmhust.modules.finance.domain.repository.write;

import java.util.Set;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.finance.domain.Meter;

/** Meter insert participates in the caller's authorized read-write transaction. */
public interface MeterWriteRepository {
  void insert(Meter meter);

  /** Locks the complete existing meter set in DB UUID order in the caller's write transaction. */
  Set<UUID> lock(Set<UUID> ids);
}
