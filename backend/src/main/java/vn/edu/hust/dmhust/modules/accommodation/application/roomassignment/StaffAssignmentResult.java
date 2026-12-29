package vn.edu.hust.dmhust.modules.accommodation.application.roomassignment;

import java.time.Instant;
import java.util.List;
import vn.edu.hust.dmhust.modules.accommodation.domain.AllocationSkip;
import vn.edu.hust.dmhust.modules.accommodation.domain.RoomAssignment;
import vn.edu.hust.dmhust.modules.housing.contract.RoomDirectoryQuery.RoomLabel;

/** An assignment as staff see it: with its labels and the candidates skipped for it. */
public record StaffAssignmentResult(
    RoomAssignment assignment,
    long version,
    Instant createdAt,
    RoomLabel room,
    StudentLabel student,
    List<AllocationSkip> skips) {
  public StaffAssignmentResult {
    skips = List.copyOf(skips);
  }
}
