package vn.edu.hust.dmhust.modules.accommodation.domain.repository.write;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.accommodation.domain.AllocationSkip;
import vn.edu.hust.dmhust.modules.accommodation.domain.RoomAssignment;

/** Writes room assignments in the caller's transaction. Rows are never deleted. */
public interface RoomAssignmentWriteRepository {

  /**
   * Stores a new assignment and returns its version. A row that a missed lock let through is
   * refused by the database and answered as {@code STUDENT_ASSIGNMENT_OVERLAP} or {@code
   * APPLICATION_ALREADY_ALLOCATED} (second guards).
   */
  long create(RoomAssignment assignment, UUID actor, Instant now);

  /** Stores the candidates skipped for this allocation. */
  void recordSkips(UUID assignmentId, List<AllocationSkip> skips);
}
