package vn.edu.hust.dmhust.modules.accommodation.domain.repository.write;

import java.util.Optional;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.accommodation.domain.CancellationRequest;

/** Writes cancellation requests in the caller's transaction. Rows are never deleted. */
public interface CancellationRequestWriteRepository {

  void insert(CancellationRequest request);

  /** The request, locked {@code FOR UPDATE} until the transaction ends; empty when absent. */
  Optional<CancellationRequest> lockById(UUID id);

  void update(CancellationRequest request);
}
