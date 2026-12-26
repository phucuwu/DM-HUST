package vn.edu.hust.dmhust.modules.accommodation.application.port.read;

import java.time.Instant;
import vn.edu.hust.dmhust.modules.accommodation.domain.RoomAssignment;

/** An assignment with the columns only staff see. */
public record StaffAssignmentRow(RoomAssignment assignment, long version, Instant createdAt) {}
