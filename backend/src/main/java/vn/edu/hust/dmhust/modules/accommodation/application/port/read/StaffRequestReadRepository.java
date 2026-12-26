package vn.edu.hust.dmhust.modules.accommodation.application.port.read;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import vn.edu.hust.dmhust.modules.accommodation.domain.CancellationRequestStatus;

/** Staff reads of cancellation requests in the caller's transaction, without a lock. */
public interface StaffRequestReadRepository {

  Optional<StaffRequestRow> find(UUID requestId);

  /** One page of the requests on these rooms; a null status does not filter. Sort: submittedAt. */
  Page<StaffRequestRow> page(Set<UUID> roomIds, CancellationRequestStatus status, Pageable page);

  /** Every request of the assignment, newest first. */
  List<StaffRequestRow> ofAssignment(UUID assignmentId);
}
