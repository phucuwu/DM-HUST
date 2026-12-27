package vn.edu.hust.dmhust.modules.accommodation.application.residency;

import vn.edu.hust.dmhust.modules.accommodation.application.roomassignment.StaffAssignmentResult;

/** The checked-in assignment; {@code alreadyCompleted} when this arrival was recorded before. */
public record CheckInResult(StaffAssignmentResult assignment, boolean alreadyCompleted) {}
