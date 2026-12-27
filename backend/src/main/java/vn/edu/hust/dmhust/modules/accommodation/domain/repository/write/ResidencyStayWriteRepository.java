package vn.edu.hust.dmhust.modules.accommodation.domain.repository.write;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.accommodation.domain.ResidencyStay;

/** Writes {@code residency_stay} in the caller's transaction. Rows are never deleted. */
public interface ResidencyStayWriteRepository {

  void create(ResidencyStay stay, UUID actor, Instant now);

  /** The row, locked {@code FOR UPDATE} until the transaction ends; empty when absent. */
  Optional<ResidencyStay> lockById(UUID id);

  /** Stores the new state of an existing row. */
  void update(ResidencyStay stay, UUID actor, Instant now);
}
