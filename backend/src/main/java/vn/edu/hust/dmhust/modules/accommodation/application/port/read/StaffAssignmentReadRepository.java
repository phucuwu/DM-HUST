package vn.edu.hust.dmhust.modules.accommodation.application.port.read;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import vn.edu.hust.dmhust.modules.accommodation.domain.AllocationSkip;
import vn.edu.hust.dmhust.modules.accommodation.domain.AssignmentStatus;

/**
 * Staff reads of room assignments in the caller's transaction, without a lock. The room sets come
 * from the caller's building scope; an empty one answers nothing.
 */
public interface StaffAssignmentReadRepository {

  Optional<StaffAssignmentRow> find(UUID assignmentId);

  /** The student's CHECKED_IN assignment. */
  Optional<StaffAssignmentRow> currentOf(UUID studentAccountId);

  /** One page of these rooms; a null filter does not filter. Sort: startDate, createdAt, id. */
  Page<StaffAssignmentRow> page(
      Set<UUID> roomIds, AssignmentStatus status, UUID studentAccountId, Pageable page);

  /** ALLOCATED assignments whose reservation has ended by {@code now}. Sort: reservedUntil, id. */
  Page<StaffAssignmentRow> noShows(Set<UUID> roomIds, Instant now, Pageable page);

  /** Every ALLOCATED assignment of these rooms, by start date, then id. */
  List<StaffAssignmentRow> allocated(Set<UUID> roomIds);

  /** CHECKED_IN assignments past the end of their reservation, by that end, then id. */
  List<StaffAssignmentRow> overstaying(Set<UUID> roomIds, Instant now);

  /** The candidates skipped for each allocation, in queue order; one without any is absent. */
  Map<UUID, List<AllocationSkip>> skipsOf(Collection<UUID> assignmentIds);
}
