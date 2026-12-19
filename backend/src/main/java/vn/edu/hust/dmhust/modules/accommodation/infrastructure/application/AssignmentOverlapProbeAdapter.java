package vn.edu.hust.dmhust.modules.accommodation.infrastructure.application;

import java.time.LocalDate;
import java.util.UUID;
import org.springframework.stereotype.Component;
import vn.edu.hust.dmhust.modules.accommodation.application.roomassignment.ReadRoomAssignmentHandler;
import vn.edu.hust.dmhust.modules.application.contract.AssignmentOverlapProbe;

/**
 * Accommodation answers 2.04's overlap question from the table it owns (contract C-13; {@code
 * specs/013-s2-applications/contracts/allocation-queue.md} r2 §6, decision L-7). B calls it inside
 * its submit or edit transaction, after taking the per-student key.
 */
@Component
public class AssignmentOverlapProbeAdapter implements AssignmentOverlapProbe {

  private final ReadRoomAssignmentHandler assignments;

  public AssignmentOverlapProbeAdapter(ReadRoomAssignmentHandler assignments) {
    this.assignments = assignments;
  }

  // TRACE: US-S2-F14-001 AC-S2-F14-001-11 BR-RM-40
  @Override
  public boolean hasOverlappingAssignment(
      UUID studentAccountId, LocalDate start, LocalDate endInclusive) {
    return assignments.hasOverlappingAssignment(studentAccountId, start, endInclusive);
  }
}
