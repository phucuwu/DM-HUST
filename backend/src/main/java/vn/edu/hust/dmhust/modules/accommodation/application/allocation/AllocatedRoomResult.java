package vn.edu.hust.dmhust.modules.accommodation.application.allocation;

import java.time.Instant;
import java.util.List;
import vn.edu.hust.dmhust.modules.accommodation.domain.AllocationSkip;
import vn.edu.hust.dmhust.modules.accommodation.domain.RoomAssignment;
import vn.edu.hust.dmhust.modules.housing.contract.RoomDirectoryQuery.RoomLabel;

/** A new ALLOCATED assignment with its labels and the candidates skipped for it. */
public record AllocatedRoomResult(
    RoomAssignment assignment,
    long version,
    Instant createdAt,
    RoomLabel room,
    StudentLabel student,
    List<AllocationSkip> skips) {
  public AllocatedRoomResult {
    skips = List.copyOf(skips);
  }
}
