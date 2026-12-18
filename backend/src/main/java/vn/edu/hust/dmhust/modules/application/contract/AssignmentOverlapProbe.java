package vn.edu.hust.dmhust.modules.application.contract;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Asks 2.05 whether a student already holds a reservation: contract {@code
 * specs/013-s2-applications/contracts/allocation-queue.md} r2 §6. Declared by 2.04, implemented by
 * 2.05 in {@code accommodation}.
 *
 * <p>Only Allocated and CheckedIn assignments count; a CheckedIn one counts at least through its
 * expected end date. The caller holds the per-student key; the probe takes no lock of its own. No
 * production fake exists: production uses 2.05's implementation.
 */
public interface AssignmentOverlapProbe {

  /** Whether the student holds a reservation overlapping {@code [start, endInclusive]}. */
  boolean hasOverlappingAssignment(UUID studentAccountId, LocalDate start, LocalDate endInclusive);
}
