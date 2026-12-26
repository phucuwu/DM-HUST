package vn.edu.hust.dmhust.modules.accommodation.domain.repository.write;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.accommodation.domain.Clearance;

/** Writes {@code clearance} in the caller's transaction. Rows are never deleted. */
public interface ClearanceWriteRepository {

  void create(Clearance clearance, UUID actor, Instant now);

  /** The row, locked {@code FOR UPDATE} until the transaction ends; empty when absent. */
  Optional<Clearance> lockById(UUID id);

  /** The stay's clearance that is not VOID, locked as {@link #lockById} does; empty when none. */
  Optional<Clearance> lockCurrentOf(UUID stayId);

  /** Stores the new state of an existing row. */
  void update(Clearance clearance, UUID actor, Instant now);
}
