package vn.edu.hust.dmhust.modules.accommodation.application.port.read;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Reads cancellation requests in the caller transaction. */
public interface CancellationRequestReadRepository {

  /** The request when its assignment belongs to {@code studentAccountId}; empty otherwise. */
  Optional<CancellationRequestRow> findOwnRequest(UUID requestId, UUID studentAccountId);

  /** Whether the assignment has a PENDING request. */
  boolean hasPending(UUID assignmentId);

  /** Every request of these assignments, newest first ({@code submittedAt} desc, then id). */
  List<CancellationRequestRow> requestsOf(Collection<UUID> assignmentIds);
}
