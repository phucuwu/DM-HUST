package vn.edu.hust.dmhust.modules.accommodation.domain.repository.write;

import java.util.Optional;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.accommodation.domain.CancellationRequest;

/** Writes cancellation requests in the caller's transaction. Rows are never deleted. */
public interface CancellationRequestWriteRepository {

  /** Stores a new request and returns it as stored. */
  CancellationRequest create(CancellationRequest request);

  /** The request, locked {@code FOR UPDATE} until the transaction ends; empty when absent. */
  Optional<CancellationRequest> lockById(UUID id);

  /** Stores the new state of an existing request and returns it as stored. */
  CancellationRequest update(CancellationRequest request);
}
