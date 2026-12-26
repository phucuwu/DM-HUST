package vn.edu.hust.dmhust.modules.accommodation.application.residency;

import vn.edu.hust.dmhust.modules.accommodation.application.roomassignment.StaffAssignmentResult;

/** Both sides of a move: the assignment it ended and the one it created. */
public record TransferResult(StaffAssignmentResult closed, StaffAssignmentResult created) {}
