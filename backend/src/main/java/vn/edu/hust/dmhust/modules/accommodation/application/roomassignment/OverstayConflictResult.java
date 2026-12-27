package vn.edu.hust.dmhust.modules.accommodation.application.roomassignment;

import java.util.List;
import vn.edu.hust.dmhust.modules.housing.contract.RoomDirectoryQuery.RoomLabel;

/**
 * A room to resolve: residents past their expected end, and the reservations of other students that
 * do not fit while they stay (AC-S2-F14-007-03).
 */
public record OverstayConflictResult(
    RoomLabel room,
    List<StaffAssignmentResult> overstaying,
    List<StaffAssignmentResult> conflicting) {
  public OverstayConflictResult {
    overstaying = List.copyOf(overstaying);
    conflicting = List.copyOf(conflicting);
  }
}
